package com.smartcard.ai.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

internal fun Context.openCardAction(intent: Intent) {
    val uri = intent.data ?: return
    val scheme = uri.scheme?.lowercase()
    val valid = when (intent.action) {
        Intent.ACTION_DIAL -> scheme == "tel"
        Intent.ACTION_SENDTO -> scheme == "mailto"
        Intent.ACTION_VIEW -> scheme == "geo" ||
            (scheme in listOf("https", "http") && !uri.host.isNullOrBlank() && uri.userInfo == null)
        else -> false
    }
    if (valid) try {
        startActivity(intent)
        return
    } catch (_: android.content.ActivityNotFoundException) {
    } catch (_: SecurityException) {
    }
    Toast.makeText(this, "Check the contact details and available apps.", Toast.LENGTH_LONG).show()
}
