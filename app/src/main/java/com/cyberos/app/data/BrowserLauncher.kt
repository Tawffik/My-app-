package com.cyberos.app.data

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent

object BrowserLauncher {

    fun open(context: Context, url: String) {
        // https-only: links arrive from RSS/shares/snapshots/backups, and a
        // non-https scheme (intent:, tel:, file:, market:) would invoke
        // another app on tap. See UrlPolicy.
        if (!UrlPolicy.isHttpsUrl(url)) return
        try {
            val intent = CustomTabsIntent.Builder().build()
            intent.launchUrl(context, Uri.parse(url))
        } catch (_: Exception) {
            // No browser available or invalid URL — fail silently, UI already validates blank links.
        }
    }
}
