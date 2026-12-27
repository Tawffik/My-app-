package com.cyberos.app.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle

/**
 * Clipboard copies of reports/notes (pentest 2026-12-27 #13) are marked
 * sensitive so Android 13+ hides them from the clipboard preview UI.
 * The extra key string is ClipDescription.EXTRA_IS_SENSITIVE (API 33);
 * using the literal keeps minSdk 26 working, older versions ignore it.
 */
object SensitiveClipboard {

    fun copy(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText(label, text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean("android.content.extra.IS_SENSITIVE", true)
            }
        }
        cm.setPrimaryClip(clip)
    }
}
