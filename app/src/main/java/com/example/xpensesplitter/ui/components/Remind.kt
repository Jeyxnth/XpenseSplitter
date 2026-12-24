package com.example.xpensesplitter.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

private val whatsApps = listOf("com.whatsapp", "com.whatsapp.w4b")

/**
 * Opens WhatsApp with [text] ready to send, so the person picks the chat. Without WhatsApp,
 * the system share sheet opens instead. Nothing is sent until the person sends it.
 */
fun sendReminder(context: Context, text: String, chooserTitle: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    val app = whatsApps.firstOrNull { pkg ->
        try {
            context.packageManager.getPackageInfo(pkg, 0); true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
    try {
        if (app != null) {
            context.startActivity(Intent(send).setPackage(app).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
    } catch (_: ActivityNotFoundException) {
        // Fall through to the share sheet.
    }
    context.startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
