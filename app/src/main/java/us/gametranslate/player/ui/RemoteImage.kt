package us.gametranslate.player.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import us.gametranslate.player.catalog.CatalogRepository
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Card art loader: plain HttpURLConnection plus a disk cache in cacheDir/thumbs, so no image library is needed.
 * Images are downsampled to about 480px wide; anything over 3 MB is skipped.
 */
object RemoteImages {
    private val memory = object : LruCache<String, ImageBitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    fun peek(url: String): ImageBitmap? = memory.get(url)

    fun load(context: Context, url: String): ImageBitmap? {
        memory.get(url)?.let { return it }
        if (!url.startsWith("https://") && !url.startsWith("http://")) return null
        val dir = File(context.cacheDir, "thumbs").apply { mkdirs() }
        val file = File(dir, CatalogRepository.sha256(url.toByteArray()).take(24))
        if (!file.exists()) {
            val c = URL(url).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 10_000; c.readTimeout = 20_000
                if (c.responseCode != 200 || c.contentLengthLong > MAX_BYTES) return null
                val bytes = c.inputStream.use { it.readNBytesCompat(MAX_BYTES) } ?: return null
                val tmp = File(dir, file.name + ".tmp"); tmp.writeBytes(bytes); tmp.renameTo(file)
            } finally { c.disconnect() }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 480) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: run {
            file.delete(); return null
        }
        return bmp.asImageBitmap().also { memory.put(url, it) }
    }

    private const val MAX_BYTES = 3 * 1024 * 1024

    private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(32 * 1024)
        while (true) {
            val n = read(buf); if (n < 0) break
            out.write(buf, 0, n)
            if (out.size() > max) return null
        }
        return out.toByteArray()
    }
}

@Composable
fun rememberRemoteImage(url: String?): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState(url?.let { RemoteImages.peek(it) }, url) {
        if (url.isNullOrBlank() || value != null) return@produceState
        value = withContext(Dispatchers.IO) { runCatching { RemoteImages.load(context, url) }.getOrNull() }
    }
    return image
}
