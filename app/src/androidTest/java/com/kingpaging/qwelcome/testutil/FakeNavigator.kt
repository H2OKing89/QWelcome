package com.kingpaging.qwelcome.testutil

import android.net.Uri
import com.kingpaging.qwelcome.navigation.Navigator

/**
 * Keep this in sync with:
 * `app/src/test/java/com/kingpaging/qwelcome/testutil/FakeNavigator.kt`
 *
 * Android instrumentation tests cannot use the unit-test source set directly,
 * so this duplicate exists intentionally until a shared test-fixtures source
 * set is introduced.
 */
class FakeNavigator : Navigator {
    data class SmsCall(
        val phoneNumber: String,
        val message: String,
    )

    data class ShareCall(
        val packageName: String?,
        val message: String,
        val chooserTitle: String,
        val subject: String?,
    )

    data class CopyCall(
        val label: String,
        val text: String,
    )

    val smsCalls = mutableListOf<SmsCall>()
    val shareCalls = mutableListOf<ShareCall>()
    val copyCalls = mutableListOf<CopyCall>()
    val clearedLabels = mutableListOf<String>()

    var clipboardSucceeds: Boolean = true

    override fun openSms(
        phoneNumber: String,
        message: String,
    ) {
        smsCalls.add(SmsCall(phoneNumber, message))
    }

    override fun shareText(
        message: String,
        chooserTitle: String,
        subject: String?,
    ) {
        shareCalls.add(ShareCall(packageName = null, message = message, chooserTitle = chooserTitle, subject = subject))
    }

    override fun shareToApp(
        packageName: String,
        message: String,
        subject: String?,
        chooserTitle: String,
    ) {
        shareCalls.add(
            ShareCall(
                packageName = packageName,
                message = message,
                chooserTitle = chooserTitle,
                subject = subject,
            ),
        )
    }

    data class FileCall(
        val uri: Uri,
        val fileName: String,
        val subject: String,
    )

    val fileCalls = mutableListOf<FileCall>()

    override fun shareFile(
        uri: Uri,
        mimeType: String,
        fileName: String,
        subject: String,
    ) {
        fileCalls.add(FileCall(uri, fileName, subject))
    }

    override fun copyToClipboard(
        label: String,
        text: String,
    ): Boolean {
        copyCalls.add(CopyCall(label, text))
        return clipboardSucceeds
    }

    override fun clearFromClipboard(label: String) {
        clearedLabels.add(label)
    }
}
