package app.leen.ui.child

/**
 * Where the pictures on the front door go, in dp. [sky] is the size of the corner
 * drawing (1 is full size). When even small pictures would reach the drawing,
 * [scrolls] is true and they stay in a column to the left of it.
 */
data class ProfilesLayout(
    val picture: Float,
    val sky: Float,
    val columns: Int,
    val top: Float,
    val scrolls: Boolean,
) {
    val itemWidth get() = picture + 24
    val itemHeight get() = picture + 72
    val gap get() = picture * 0.2f

    fun width(columns: Int) = columns * itemWidth + (columns - 1) * gap
    fun height(rows: Int) = rows * itemHeight + (rows - 1) * gap
}

const val PROFILES_MARGIN = 24f

/** How tall the corner drawing is; it is 1.32 times as wide. */
fun skyHeight(width: Float, height: Float, scale: Float) = minOf(height * 0.5f, width * 0.42f) * scale

/** Takes the largest pictures, then the largest drawing, that do not touch each other. */
fun layOutProfiles(count: Int, width: Float, height: Float): ProfilesLayout {
    for (picture in listOf(160f, 140f, 120f, 100f)) {
        for (sky in listOf(1f, 0.85f, 0.7f, 0.55f)) {
            val plan = ProfilesLayout(picture, sky, 1, 0f, scrolls = false)
            val most = columnsIn(width, plan)
            val rows = (count + most - 1) / most
            val columns = (count + rows - 1) / rows // evens out the rows
            val tall = plan.height(rows)
            val right = (width + plan.width(columns)) / 2
            val top = minOf((height - tall) / 2, freeAbove(right, width, height, sky) - tall)
            if (top >= PROFILES_MARGIN) return plan.copy(columns = columns, top = top)
        }
    }
    val small = ProfilesLayout(100f, 0.55f, 1, PROFILES_MARGIN, scrolls = true)
    return small.copy(columns = columnsIn(width - skyHeight(width, height, small.sky) * 1.32f, small))
}

private fun columnsIn(width: Float, plan: ProfilesLayout) =
    ((width - 2 * PROFILES_MARGIN + plan.gap) / (plan.itemWidth + plan.gap)).toInt().coerceAtLeast(1)

/** The lowest point something may reach whose right side is at [right]: clouds lie low, the moon and bunny stand higher. */
private fun freeAbove(right: Float, width: Float, height: Float, sky: Float): Float {
    val u = skyHeight(width, height, sky)
    return when {
        right > width - u * 1.02f -> height - u * 0.94f
        right > width - u * 1.34f -> height - u * 0.4f
        else -> height - PROFILES_MARGIN
    }
}
