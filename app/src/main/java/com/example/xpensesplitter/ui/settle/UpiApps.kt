package com.example.xpensesplitter.ui.settle

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import androidx.core.net.toUri

/** Google Pay's package on Android (India). */
const val GOOGLE_PAY_PACKAGE = "com.google.android.apps.nbu.paisa.user"

/** Which payment apps this phone has. Needs the <queries> entries in the manifest. */
data class PayApps(
    /** Google Pay is installed and opens `upi://pay` links. */
    val googlePay: Boolean,
    /** Any UPI app other than Google Pay opens `upi://pay` links. */
    val otherUpi: Boolean,
) {
    val anyUpi: Boolean get() = googlePay || otherUpi

    companion object {
        val None = PayApps(googlePay = false, otherUpi = false)
    }
}

private fun Context.upiHandlers(): List<ResolveInfo> {
    val intent = Intent(Intent.ACTION_VIEW, "upi://pay".toUri())
    return if (Build.VERSION.SDK_INT >= 33) {
        packageManager.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        packageManager.queryIntentActivities(intent, 0)
    }
}

fun Context.payApps(): PayApps {
    val packages = upiHandlers().map { it.activityInfo.packageName }.toSet()
    return PayApps(googlePay = GOOGLE_PAY_PACKAGE in packages, otherUpi = (packages - GOOGLE_PAY_PACKAGE).isNotEmpty())
}

/** Opens a `upi://pay` link in Google Pay. */
fun googlePayIntent(link: String): Intent =
    Intent(Intent.ACTION_VIEW, link.toUri()).setPackage(GOOGLE_PAY_PACKAGE)

/** Opens a `upi://pay` link in any UPI app the person picks. */
fun upiChooserIntent(link: String, title: String): Intent =
    Intent.createChooser(Intent(Intent.ACTION_VIEW, link.toUri()), title)

/** Opens Google Pay's home screen, for paying someone with no UPI ID by phone number or QR. */
fun Context.googlePayHomeIntent(): Intent? = packageManager.getLaunchIntentForPackage(GOOGLE_PAY_PACKAGE)
