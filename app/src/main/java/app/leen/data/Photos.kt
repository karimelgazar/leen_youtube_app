package app.leen.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.util.Log
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Profile pictures. Only the part a parent framed is kept, as a small file of our
 * own, so it does not matter what later happens to the original.
 */
class Photos(context: Context) {
    private val resolver = context.contentResolver
    private val folder = File(context.filesDir, "photos")

    /** Reads a picture for framing, or returns null if that is not possible. */
    suspend fun open(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scale = (OPEN_SIZE / maxOf(info.size.width, info.size.height)).coerceAtMost(1f)
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1),
                )
            }
        } catch (e: Exception) {
            Log.w("Leen", "Could not open the picture", e)
            null
        }
    }

    /** Stores the framed square and returns its path, or null if the tablet is full. */
    suspend fun save(picture: Bitmap, crop: Crop): String? = withContext(Dispatchers.IO) {
        try {
            val square = Bitmap.createBitmap(SAVED_SIZE, SAVED_SIZE, Bitmap.Config.ARGB_8888)
            val scale = SAVED_SIZE / crop.side
            val target = RectF(
                -crop.left * scale, -crop.top * scale,
                (picture.width - crop.left) * scale, (picture.height - crop.top) * scale,
            )
            Canvas(square).apply {
                drawColor(android.graphics.Color.WHITE) // behind see-through pictures
                drawBitmap(picture, null, target, Paint(Paint.FILTER_BITMAP_FLAG))
            }
            folder.mkdirs()
            val file = File(folder, "${UUID.randomUUID()}.jpg")
            file.outputStream().use { square.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            file.path
        } catch (e: Exception) {
            Log.w("Leen", "Could not save the picture", e)
            null
        }
    }

    /** Deletes replaced and abandoned pictures. */
    fun keepOnly(used: Set<String>) {
        folder.listFiles()?.filter { it.path !in used }?.forEach { it.delete() }
    }

    private companion object {
        const val OPEN_SIZE = 2048f
        const val SAVED_SIZE = 512
    }
}
