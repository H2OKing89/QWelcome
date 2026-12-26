package com.kingpaging.qwelcome.navigation

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import com.kingpaging.qwelcome.R

/**
 * Abstraction for navigation and intent-based actions.
 *
 * This interface decouples the ViewModel from Android's Context-dependent
 * operations, improving testability and following clean architecture principles.
 *
 * In production, use [AndroidNavigator] which delegates to the actual Android APIs.
 * In tests, provide a mock implementation to verify behavior without side effects.
 */
interface Navigator {
    /**
     * Opens the SMS app with a pre-filled message.
     * @param phoneNumber The recipient's phone number (E.164 format recommended)
     * @param message The message body to pre-fill
     * @return true if a messaging app was opened. If not, the technician has already been told.
     */
    fun openSms(
        phoneNumber: String,
        message: String,
    ): Boolean

    /**
     * Opens the system share sheet with the given text content.
     * @param message The text content to share
     * @param chooserTitle The title shown on the share chooser dialog
     */
    fun shareText(
        message: String,
        chooserTitle: String = "Share via...",
    )

    /** Opens the system share sheet for a file. Only the chosen app may read it. */
    fun shareFile(
        uri: Uri,
        mimeType: String,
        fileName: String,
        subject: String,
    )
}

private const val TAG = "AndroidNavigator"

/**
 * Production implementation of [Navigator] that uses Android APIs.
 *
 * @param context Application context for starting activities and accessing system services.
 *                Using application context avoids memory leaks.
 */
class AndroidNavigator(
    private val context: Context,
) : Navigator {
    override fun openSms(
        phoneNumber: String,
        message: String,
    ): Boolean {
        val smsUri = Uri.fromParts("smsto", phoneNumber, null)
        val intent =
            Intent(Intent.ACTION_SENDTO, smsUri).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        // Started without a chooser: Android opens a chooser even if there is no app to choose from.
        val problem =
            try {
                context.startActivity(intent)
                return true
            } catch (e: ActivityNotFoundException) {
                Log.e(TAG, "No SMS app available", e)
                R.string.toast_no_messaging_app
            } catch (e: Exception) {
                Log.e(TAG, "Failed to open SMS app: ${e::class.java.simpleName}", e)
                R.string.toast_unable_open_messaging
            }
        Toast.makeText(context, problem, Toast.LENGTH_SHORT).show()
        return false
    }

    override fun shareText(
        message: String,
        chooserTitle: String,
    ) {
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        val chooserIntent =
            Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        try {
            context.startActivity(chooserIntent)
        } catch (e: ActivityNotFoundException) {
            Log.e(TAG, "No share target available", e)
            Toast.makeText(context, R.string.toast_no_share_app, Toast.LENGTH_SHORT).show()
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException opening share sheet", e)
            Toast.makeText(context, R.string.toast_unable_share, Toast.LENGTH_SHORT).show()
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "IllegalArgumentException opening share sheet", e)
            Toast.makeText(context, R.string.toast_unable_share, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open share sheet: ${e::class.java.simpleName}", e)
            Toast.makeText(context, R.string.toast_unable_share, Toast.LENGTH_SHORT).show()
        }
    }

    override fun shareFile(
        uri: Uri,
        mimeType: String,
        fileName: String,
        subject: String,
    ) {
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                // Shows the file name in the share sheet, and carries the permission to read the file.
                clipData = ClipData.newRawUri(fileName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        try {
            context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Log.e(TAG, "No share target available for a file", e)
            Toast.makeText(context, R.string.toast_no_share_app, Toast.LENGTH_SHORT).show()
        }
    }
}
