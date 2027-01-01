package app.leen.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Profile pictures, copied into the app as small squares. */
class Photos(private val context: Context) {

    /** Returns the path of the copy, or null if the picture could not be read. */
    suspend fun import(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val picture = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val shortest = minOf(info.size.width, info.size.height)
                val scale = (SIZE.toFloat() / shortest).coerceAtMost(1f)
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1),
                )
            }
            val side = minOf(picture.width, picture.height)
            val square = Bitmap.createBitmap(picture, (picture.width - side) / 2, (picture.height - side) / 2, side, side)
            val file = File(context.filesDir, "photos/${UUID.randomUUID()}.jpg").apply { parentFile?.mkdirs() }
            file.outputStream().use { square.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            file.path
        } catch (e: Exception) {
            Log.w("Leen", "Could not import the picture", e)
            null
        }
    }

    fun delete(path: String) {
        File(path).delete()
    }

    private companion object {
        const val SIZE = 512
    }
}
