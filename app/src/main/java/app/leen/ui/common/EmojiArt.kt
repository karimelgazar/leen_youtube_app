package app.leen.ui.common

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.ColorUtils

/**
 * An emoji cut out exactly around its visible pixels, so it can be centred
 * precisely (fonts add uneven space around each one), and a circle colour that suits it.
 */
class EmojiArt private constructor(val image: ImageBitmap, val background: Color) {
    companion object {
        private const val SIZE = 224
        private val cache = LruCache<String, EmojiArt>(48)

        fun of(emoji: String): EmojiArt = cache[emoji] ?: draw(emoji).also { cache.put(emoji, it) }

        private fun draw(emoji: String): EmojiArt {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = SIZE * 0.72f
                textAlign = Paint.Align.CENTER
            }
            val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            val baseline = SIZE / 2f - (paint.ascent() + paint.descent()) / 2
            Canvas(bitmap).drawText(emoji, SIZE / 2f, baseline, paint)
            val pixels = IntArray(SIZE * SIZE)
            bitmap.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)

            var left = SIZE
            var top = SIZE
            var right = -1
            var bottom = -1
            pixels.forEachIndexed { i, pixel ->
                if (pixel ushr 24 > 24) {
                    left = minOf(left, i % SIZE)
                    right = maxOf(right, i % SIZE)
                    top = minOf(top, i / SIZE)
                    bottom = maxOf(bottom, i / SIZE)
                }
            }
            val cut = if (right < 0) bitmap else Bitmap.createBitmap(bitmap, left, top, right - left + 1, bottom - top + 1)
            return EmojiArt(cut.asImageBitmap(), backgroundFor(pixels))
        }

        /** The emoji's strongest colour: as a pastel behind dark emoji, deeper behind light ones. */
        private fun backgroundFor(pixels: IntArray): Color {
            val weight = FloatArray(24)
            val hsl = FloatArray(3)
            var brightness = 0f
            var count = 0
            for (i in pixels.indices step 3) {
                if (pixels[i] ushr 24 < 200) continue
                ColorUtils.colorToHSL(pixels[i], hsl)
                brightness += hsl[2]
                count++
                // Greys have no real hue, and near-black or near-white hardly show theirs.
                weight[(hsl[0] / 15).toInt() % 24] += hsl[1] * (1 - kotlin.math.abs(2 * hsl[2] - 1))
            }
            if (count == 0) return Color(0xFFE6DAFC)
            val strongest = weight.indices.maxBy { weight[it] }
            val colourful = weight[strongest] / count > 0.02f
            val light = brightness / count > 0.62f
            return Color(
                ColorUtils.HSLToColor(
                    floatArrayOf(
                        if (colourful) strongest * 15 + 7.5f else 262f,
                        if (light) 0.62f else 0.8f,
                        if (light) 0.7f else 0.87f,
                    )
                )
            )
        }
    }
}
