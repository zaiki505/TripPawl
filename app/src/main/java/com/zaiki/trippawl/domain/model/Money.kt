package com.zaiki.trippawl.domain.model

import java.util.Locale

/** "RM 12.50" */
fun formatMoney(currencySymbol: String, amount: Double): String =
    "$currencySymbol ${String.format(Locale.US, "%.2f", amount)}"
