package com.zaiki.trippawl.domain.model

/** "1 trip", "3 trips". */
fun countLabel(count: Int, noun: String): String = if (count == 1) "1 $noun" else "$count ${noun}s"
