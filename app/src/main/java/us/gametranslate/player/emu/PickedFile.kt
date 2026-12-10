package us.gametranslate.player.emu

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.util.zip.ZipInputStream

/** A file the player picked with the system picker, read into memory. A .zip yields its first matching entry. */
class PickedFile(val name: String, val bytes: ByteArray) {
    companion object {
        const val MAX_BYTES = 64L * 1024 * 1024

        fun read(context: Context, uri: Uri, accept: (String) -> Boolean): PickedFile? {
            val resolver = context.contentResolver
            val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: "file"
            resolver.openInputStream(uri)!!.use { input ->
                if (name.lowercase().endsWith(".zip")) {
                    ZipInputStream(input.buffered()).use { zip ->
                        while (true) {
                            val e = zip.nextEntry ?: return null
                            val inner = e.name.substringAfterLast('/')
                            if (!e.isDirectory && accept(inner)) return PickedFile(inner, zip.readLimited())
                        }
                    }
                }
                return if (accept(name)) PickedFile(name, input.readLimited()) else null
            }
        }

        private fun java.io.InputStream.readLimited(): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = read(buf); if (n < 0) break
                total += n
                if (total > MAX_BYTES) throw IllegalStateException("File is too large")
                out.write(buf, 0, n)
            }
            return out.toByteArray()
        }
    }
}
