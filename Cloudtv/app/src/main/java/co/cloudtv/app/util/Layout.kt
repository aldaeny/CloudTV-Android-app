package co.cloudtv.app.util

/** Responsive grid: the reference phone layout uses 2 columns; wider screens adapt. */
object Layout {
    fun gridColumns(screenWidthDp: Int): Int = when {
        screenWidthDp >= 840 -> 4
        screenWidthDp >= 600 -> 3
        else -> 2
    }
}
