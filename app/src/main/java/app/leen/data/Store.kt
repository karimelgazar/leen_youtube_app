package app.leen.data

import android.util.AtomicFile
import android.util.Log
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/** Keeps one value in a JSON file. Writes happen in order, in the background. */
class Store<T>(
    file: File,
    private val serializer: KSerializer<T>,
    private val default: T,
    private val scope: CoroutineScope,
) {
    private val file = AtomicFile(file)
    private val writer = Dispatchers.IO.limitedParallelism(1)

    fun load(): T {
        if (!file.baseFile.exists()) return default
        return try {
            json.decodeFromString(serializer, file.readFully().decodeToString())
        } catch (e: Exception) {
            // Keep the unreadable file so nothing is lost for good.
            Log.e("Leen", "Could not read ${file.baseFile.name}", e)
            file.baseFile.copyTo(File(file.baseFile.path + ".unreadable"), overwrite = true)
            default
        }
    }

    fun save(value: T) {
        scope.launch(writer) {
            val out = file.startWrite()
            try {
                out.write(json.encodeToString(serializer, value).encodeToByteArray())
                file.finishWrite(out)
            } catch (e: Exception) {
                file.failWrite(out)
                Log.e("Leen", "Could not save ${file.baseFile.name}", e)
            }
        }
    }

    private companion object {
        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }
    }
}
