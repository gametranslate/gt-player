package us.gametranslate.player.emu

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Keeps imported ROMs in app-private storage (filesDir/roms). The player's original file is never modified.
 * Milestone 2 test store; milestone 3 replaces it with per-game folders and patching.
 */
class RomStore(private val context: Context) {
    val romDir: File get() = File(context.filesDir, "roms").apply { mkdirs() }

    fun list(): List<File> =
        romDir.listFiles()?.filter { GameSystem.fromFileName(it.name) != null }?.sortedBy { it.name.lowercase() } ?: emptyList()

    sealed interface ImportResult {
        data class Ok(val file: File, val system: GameSystem) : ImportResult
        data class Unsupported(val name: String) : ImportResult
    }

    /** Copies the picked file (or the single ROM inside a .zip) into private storage. Runs on a background thread. */
    fun import(uri: Uri): ImportResult {
        val name = displayName(uri) ?: "game"
        val resolver = context.contentResolver
        if (name.lowercase().endsWith(".zip")) {
            resolver.openInputStream(uri)!!.use { raw ->
                ZipInputStream(raw.buffered()).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        if (entry.isDirectory) continue
                        val inner = entry.name.substringAfterLast('/')
                        val system = GameSystem.fromFileName(inner) ?: continue
                        val out = File(romDir, safe(inner))
                        out.outputStream().use { zip.copyTo(it) }
                        return ImportResult.Ok(out, system)
                    }
                }
            }
            return ImportResult.Unsupported(name)
        }
        val system = GameSystem.fromFileName(name) ?: return ImportResult.Unsupported(name)
        val out = File(romDir, safe(name))
        resolver.openInputStream(uri)!!.use { input -> out.outputStream().use { input.copyTo(it) } }
        return ImportResult.Ok(out, system)
    }

    private fun displayName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    private fun safe(name: String) = name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
}
