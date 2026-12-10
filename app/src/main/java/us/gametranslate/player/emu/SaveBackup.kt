package us.gametranslate.player.emu

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Player preferences kept on the phone. */
class AppSettings(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** On-screen controls opacity, 0.3..1. */
    var controlsOpacity: Float
        get() = prefs.getFloat("controls_opacity", 1f)
        set(v) = prefs.edit().putFloat("controls_opacity", v.coerceIn(0.3f, 1f)).apply()

    /** Fast forward speed: 2, 4, 6, 8 or 10 times normal. */
    var fastSpeed: Int
        get() = prefs.getInt("fast_speed", 2).let { s -> FAST_SPEEDS.firstOrNull { it == s } ?: 2 }
        set(v) = prefs.edit().putInt("fast_speed", v.coerceIn(2, 10)).apply()

    var showFps: Boolean
        get() = prefs.getBoolean("show_fps", false)
        set(v) = prefs.edit().putBoolean("show_fps", v).apply()

    var haptics: Boolean
        get() = prefs.getBoolean("haptics", true)
        set(v) = prefs.edit().putBoolean("haptics", v).apply()

    companion object { val FAST_SPEEDS = listOf(2, 4, 6, 8, 10) }
}

/**
 * Backs up every save (in-game SRAM and save states) into one zip the player keeps wherever they like,
 * and restores it. Only save files go in: never a ROM or a translated game.
 */
object SaveBackup {
    private const val GAMES = "games/"
    private const val LOOSE = "other/"

    data class Result(val files: Int, val skipped: Int)

    fun export(context: Context, uri: Uri): Result {
        var n = 0
        context.contentResolver.openOutputStream(uri, "wt")!!.use { raw ->
            ZipOutputStream(raw).use { zip ->
                fun add(prefix: String, dir: File) {
                    dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") && it.length() > 0 }?.forEach { f ->
                        zip.putNextEntry(ZipEntry(prefix + f.name)); f.inputStream().use { it.copyTo(zip) }; zip.closeEntry(); n++
                    }
                }
                File(context.filesDir, GameLibrary.DIR).listFiles()?.forEach { add("$GAMES${it.name}/", File(it, "saves")) }
                File(context.filesDir, "saves").listFiles()?.forEach { add("$LOOSE${it.name}/", it) }
            }
        }
        return Result(n, 0)
    }

    /** Writes saves back for games that are installed on this phone; others are counted as skipped. */
    fun restore(context: Context, uri: Uri): Result {
        var n = 0; var skipped = 0
        val games = File(context.filesDir, GameLibrary.DIR)
        context.contentResolver.openInputStream(uri)!!.use { raw ->
            ZipInputStream(raw).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    val parts = e.name.split('/')
                    val target: File? = when {
                        e.isDirectory || parts.size != 3 || parts.any { it.isEmpty() || it == ".." || it == "." || '\\' in it || ':' in it } -> null
                        parts[0] + "/" == GAMES -> File(games, parts[1]).takeIf { it.isDirectory }?.let { File(it, "saves/" + parts[2]) }
                        parts[0] + "/" == LOOSE -> File(context.filesDir, "saves/${parts[1]}/${parts[2]}")
                        else -> null
                    }
                    if (target == null) { if (!e.isDirectory) skipped++; continue }
                    target.parentFile!!.mkdirs()
                    val tmp = File(target.parentFile, target.name + ".tmp")
                    tmp.outputStream().use { out -> copyLimited(zip, out, 64L * 1024 * 1024) }
                    target.delete(); tmp.renameTo(target); n++
                }
            }
        }
        return Result(n, skipped)
    }

    private fun copyLimited(input: java.io.InputStream, out: java.io.OutputStream, max: Long) {
        val buf = ByteArray(64 * 1024); var total = 0L
        while (true) {
            val r = input.read(buf); if (r < 0) break
            total += r; if (total > max) throw java.io.IOException("Backup entry too large")
            out.write(buf, 0, r)
        }
    }
}
