package com.zaiki.trippawl.ui.components

import android.content.Context
import android.content.Intent

/** Opens Android's share sheet, where the user picks who gets [text]. */
fun Context.shareText(text: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, null))
}
