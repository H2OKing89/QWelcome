package com.kingpaging.qwelcome.testutil

import android.net.Uri
import com.kingpaging.qwelcome.navigation.Navigator

class FakeNavigator : Navigator {
    data class SmsCall(
        val phoneNumber: String,
        val message: String,
    )

    data class ShareCall(
        val message: String,
        val chooserTitle: String,
    )

    val smsCalls = mutableListOf<SmsCall>()
    val shareCalls = mutableListOf<ShareCall>()

    /** Set to false for a phone without a messaging app. */
    var hasMessagingApp: Boolean = true

    override fun openSms(
        phoneNumber: String,
        message: String,
    ): Boolean {
        smsCalls.add(SmsCall(phoneNumber, message))
        return hasMessagingApp
    }

    override fun shareText(
        message: String,
        chooserTitle: String,
    ) {
        shareCalls.add(ShareCall(message = message, chooserTitle = chooserTitle))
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
}
