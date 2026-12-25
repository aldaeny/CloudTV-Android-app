package co.cloudtv.app.util

/**
 * Number of grid columns by available width. Phones keep the reference two-column layout;
 * tablets and 10-foot TV layouts use more columns so cards stay readable and reachable by D-pad.
 */
fun gridColumnsForWidthDp(widthDp: Int): Int = when {
    widthDp >= 900 -> 4
    widthDp >= 600 -> 3
    else -> 2
}
