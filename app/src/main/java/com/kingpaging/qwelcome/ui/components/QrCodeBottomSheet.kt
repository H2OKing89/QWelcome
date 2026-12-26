@file:OptIn(ExperimentalMaterial3Api::class)

package com.kingpaging.qwelcome.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.QrCodeImageService
import com.kingpaging.qwelcome.data.WifiQrImageRequest
import com.kingpaging.qwelcome.data.renderWifiQrBitmap
import com.kingpaging.qwelcome.data.wifiQrArtworkLabels
import com.kingpaging.qwelcome.util.WifiQrGenerator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ARTWORK_PREVIEW_WIDTH = 1280

// Time enough to aim a camera. After that, a phone left on a table must be able to lock itself.
private const val SCREEN_ON_MILLIS = 5 * 60 * 1000L

@Composable
fun QrCodeBottomSheet(
    ssid: String,
    password: String,
    isOpenNetwork: Boolean = false,
    securityType: WifiQrGenerator.SecurityType = WifiQrGenerator.DEFAULT_SECURITY_TYPE,
    isHiddenNetwork: Boolean = false,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val imageService = remember(context) { QrCodeImageService(context) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val request =
        remember(ssid, password, isOpenNetwork, securityType, isHiddenNetwork) {
            WifiQrImageRequest(ssid, password, isOpenNetwork, securityType, isHiddenNetwork)
        }
    val wifiString =
        remember(request) {
            try {
                request.payload()
            } catch (_: IllegalArgumentException) {
                null
            }
        }
    if (wifiString == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.title_wifi_qr_code)) },
            text = { Text(stringResource(R.string.error_qr_invalid_credentials)) },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
        )
        return
    }
    val preview = rememberQrArtworkPreview(request)
    val actionController =
        remember(context, imageService, scope, haptic) {
            QrCodeActionController(context, imageService, scope, haptic)
        }
    val saveQrCode: () -> Unit = { actionController.save(request) }
    // Android answers a second question with no at once, while the first one is still on the screen.
    var askingForStorage by remember { mutableStateOf(false) }
    val storagePermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            askingForStorage = false
            if (granted) {
                saveQrCode()
            } else {
                haptic.failed()
                showMessage(context, R.string.toast_permission_denied)
            }
        }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val keepScreenOn = keepScreenOnWhileScanning()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        QrCodeScrollableContent(
            qrPainter = preview.painter,
            previewFailed = preview.failed,
            network = QrCodeNetworkDetails(ssid, request.isOpen, request.effectiveSecurityType, password),
            isSaving = actionController.isSaving,
            isSharing = actionController.isSharing,
            isPrinting = actionController.isPrinting,
            actions =
                QrCodeSheetActions(
                    onSave = {
                        if (
                            Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            if (!askingForStorage) {
                                askingForStorage = true
                                storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            }
                        } else {
                            saveQrCode()
                        }
                    },
                    onPrint = { actionController.print(request) },
                    onShare = { actionController.share(request) },
                ),
            modifier = if (keepScreenOn) Modifier.keepScreenOn() else Modifier,
        )
    }
}

/**
 * True for [SCREEN_ON_MILLIS] after the code was opened. Turning the phone does not start the time again.
 * The end is retained, not saved: if Android closed the app meanwhile, the next sheet would still get
 * the old end.
 */
@Composable
private fun keepScreenOnWhileScanning(): Boolean {
    val endsAt = retain { SystemClock.elapsedRealtime() + SCREEN_ON_MILLIS }
    val keepScreenOn by produceState(initialValue = SystemClock.elapsedRealtime() < endsAt) {
        delay(endsAt - SystemClock.elapsedRealtime())
        value = false
    }
    return keepScreenOn
}

/**
 * Does one thing at a time with the sign. A save outlives the sheet: once started it is finished and
 * reported, even when the sheet was closed or the phone was turned meanwhile.
 */
internal class QrCodeActionController(
    private val context: Context,
    private val imageService: QrCodeImageService,
    private val scope: CoroutineScope,
    private val haptic: HapticFeedback,
) {
    var isSaving by mutableStateOf(false)
        private set
    var isSharing by mutableStateOf(false)
        private set
    var isPrinting by mutableStateOf(false)
        private set
    val isBusy: Boolean
        get() = isSaving || isSharing || isPrinting

    fun save(request: WifiQrImageRequest) {
        if (isBusy) return
        isSaving = true
        // Undispatched, so that closing the sheet in the same moment cannot stop the save from starting.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                withContext(NonCancellable) {
                    runQrAction(context, haptic, R.string.toast_qr_save_failed) {
                        imageService.saveToGallery(request)
                        haptic.worked()
                        showMessage(context, R.string.toast_qr_saved)
                    }
                }
            } finally {
                isSaving = false
            }
        }
    }

    fun share(request: WifiQrImageRequest) {
        if (isBusy) return
        isSharing = true
        scope.launch {
            try {
                runQrAction(context, haptic, R.string.toast_qr_share_failed) {
                    val resources = context.resources
                    val uri = imageService.prepareShare(request)
                    val intent =
                        Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(
                                Intent.EXTRA_TEXT,
                                request.shareText { id, details -> resources.getString(id, *details) },
                            )
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                    context.startActivity(
                        Intent.createChooser(intent, resources.getString(R.string.chooser_share_wifi_qr)),
                    )
                }
            } finally {
                isSharing = false
            }
        }
    }

    fun print(request: WifiQrImageRequest) {
        if (isBusy) return
        isPrinting = true
        scope.launch {
            var submitted = false
            try {
                runQrAction(context, haptic, R.string.qr_print_failed) {
                    printWifiQrArtwork(context, request) { isPrinting = false }
                    submitted = true
                }
            } finally {
                if (!submitted) isPrinting = false
            }
        }
    }
}

private data class QrArtworkPreview(
    val painter: Painter? = null,
    val failed: Boolean = false,
)

@Composable
private fun rememberQrArtworkPreview(request: WifiQrImageRequest): QrArtworkPreview {
    val labels = wifiQrArtworkLabels(androidx.compose.ui.platform.LocalResources.current)
    val preview by produceState(QrArtworkPreview(), request, labels) {
        value = QrArtworkPreview()
        var pendingBitmap: Bitmap? = null
        try {
            val bitmap =
                withContext(Dispatchers.Default) {
                    renderWifiQrBitmap(request, ARTWORK_PREVIEW_WIDTH, labels).also { pendingBitmap = it }
                }
            value = QrArtworkPreview(BitmapPainter(bitmap.asImageBitmap()))
            // A displayed bitmap follows painter/GC ownership so a pending display list stays valid.
            pendingBitmap = null
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: java.io.IOException) {
            Log.e("QrCodeBottomSheet", "QR artwork preview failed", exception)
            value = QrArtworkPreview(failed = true)
        } catch (exception: IllegalArgumentException) {
            Log.e("QrCodeBottomSheet", "QR artwork preview failed", exception)
            value = QrArtworkPreview(failed = true)
        } catch (exception: IllegalStateException) {
            Log.e("QrCodeBottomSheet", "QR artwork preview failed", exception)
            value = QrArtworkPreview(failed = true)
        } finally {
            // Also covers cancellation while the result is dispatched back to Main.
            pendingBitmap?.recycle()
        }
    }
    return preview
}

// The gallery, the print service and other apps can pass on any error. None of them may close the app.
@Suppress("TooGenericExceptionCaught")
private suspend fun runQrAction(
    context: Context,
    haptic: HapticFeedback,
    messageRes: Int,
    action: suspend () -> Unit,
) {
    try {
        action()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        Log.e("QrCodeBottomSheet", "QR image action failed", exception)
        haptic.failed()
        showMessage(context, if (exception is SecurityException) R.string.toast_permission_denied else messageRes)
    }
}

/** Uses the app itself, because the screen may be gone by now. */
private fun showMessage(
    context: Context,
    messageRes: Int,
) = Toast.makeText(context.applicationContext, messageRes, Toast.LENGTH_SHORT).show()
