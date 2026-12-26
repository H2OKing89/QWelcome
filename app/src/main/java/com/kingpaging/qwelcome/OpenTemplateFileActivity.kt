package com.kingpaging.qwelcome

import android.content.ContentResolver
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kingpaging.qwelcome.ui.StartupGate
import com.kingpaging.qwelcome.ui.templates.AddTemplatesScreen
import com.kingpaging.qwelcome.ui.templates.readSharedFile
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.viewmodel.factory.AppViewModelProvider
import com.kingpaging.qwelcome.viewmodel.templates.AddTemplatesViewModel

/**
 * Shows the templates of a file that was tapped in another app, for example a mail or files app.
 *
 * A window of its own, because Android opens it on top of that app: MainActivity there would be a second,
 * empty form. Any app can start it, so it uses nothing of the request but the address of the file, and
 * stores nothing before a tap on Add.
 */
class OpenTemplateFileActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val application = application as QWelcomeApplication
        val uri = intent.data?.takeIf { it.scheme == ContentResolver.SCHEME_CONTENT }
        setContent {
            CyberpunkTheme {
                StartupGate(application.startupCoordinator) {
                    // The same setting as in the app. Pictures stay blocked until it has been read.
                    val settings by application.appContainer.settingsStore.privacySettingsFlow
                        .collectAsStateWithLifecycle(initialValue = null)
                    val allowsPictures = settings?.screenCaptureProtectionEnabled == false
                    SideEffect {
                        val flag = WindowManager.LayoutParams.FLAG_SECURE
                        window.setFlags(if (allowsPictures) 0 else flag, flag)
                    }
                    val viewModel: AddTemplatesViewModel =
                        viewModel(factory = AppViewModelProvider(application.appContainer))
                    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                    LaunchedEffect(viewModel) {
                        if (!viewModel.hasStarted) viewModel.load { uri?.let { readSharedFile(contentResolver, it) } }
                    }
                    AddTemplatesScreen(
                        uiState = uiState,
                        isFile = true,
                        onRetry = null,
                        onChooseReplace = viewModel::chooseReplace,
                        onConfirm = viewModel::confirm,
                        onClose = ::finish,
                        results = viewModel.results,
                    )
                }
            }
        }
    }
}
