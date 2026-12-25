package co.cloudtv.app.util

import java.text.NumberFormat

/** Formats counts with the active locale's grouping (for example 11,445). */
fun formatCount(value: Int): String = NumberFormat.getIntegerInstance().format(value.toLong())
