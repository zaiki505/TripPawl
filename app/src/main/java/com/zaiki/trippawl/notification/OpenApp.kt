package com.zaiki.trippawl.notification

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.zaiki.trippawl.MainActivity

/** What tapping a notification does when it has no screen of its own to open. */
internal fun Context.openAppIntent(): PendingIntent = PendingIntent.getActivity(
    this,
    0,
    Intent(this, MainActivity::class.java)
        .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
)
