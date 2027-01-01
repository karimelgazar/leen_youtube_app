package app.leen.data

/** The square of a picture that stays, in the picture's own pixels. */
data class Crop(val left: Float, val top: Float, val side: Float)

/**
 * How a parent framed a picture inside a round window. [zoom] 1 just fills the
 * window; [x] and [y] move the picture's middle, in window widths.
 */
data class Framing(val zoom: Float = 1f, val x: Float = 0f, val y: Float = 0f) {

    /** Keeps the window covered, so there are never empty edges. */
    fun within(width: Int, height: Int): Framing {
        val z = zoom.coerceIn(1f, MAX_ZOOM)
        val shortest = minOf(width, height).toFloat()
        val roomX = (width / shortest * z - 1) / 2
        val roomY = (height / shortest * z - 1) / 2
        return Framing(z, x.coerceIn(-roomX, roomX), y.coerceIn(-roomY, roomY))
    }

    fun crop(width: Int, height: Int): Crop {
        val side = minOf(width, height) / zoom
        return Crop(width / 2f - side / 2 - x * side, height / 2f - side / 2 - y * side, side)
    }

    companion object {
        const val MAX_ZOOM = 6f
    }
}
