package us.gametranslate.player.emu

import android.content.Context
import org.json.JSONObject
import us.gametranslate.player.patch.CheckedRom
import us.gametranslate.player.patch.PatchInfo
import us.gametranslate.player.patch.Patcher
import us.gametranslate.player.patch.crc32
import us.gametranslate.player.patch.crcHex
import java.io.File

/** A translated game ready to play: filesDir/games/<id>/{game.<ext>, original.<ext>, game.json, saves/}. */
data class InstalledGame(
    val id: String,
    val title: String,
    val system: GameSystem,
    val version: String,
    val sourceCrc: String,
    val targetCrc: String,
    val dir: File,
    /** Site catalog id, when the game came from the catalog. */
    val catalogId: Int? = null,
    val patchSha256: String = "",
    val thumb: String = "",
) {
    val gameFile: File get() = File(dir, "game." + system.extensions.first())
    val originalFile: File get() = File(dir, "original." + system.extensions.first())
}

class GameLibrary(context: Context) {
    private val root = File(context.filesDir, DIR).apply { mkdirs() }

    fun list(): List<InstalledGame> =
        root.listFiles()?.mapNotNull { read(it) }?.sortedBy { it.title.lowercase() } ?: emptyList()

    /**
     * Applies [patch] to [rom] and stores the result. The original ROM is kept (header removed) so a newer
     * patch version can be applied later without asking for the file again.
     */
    fun install(id: String, title: String, version: String, system: GameSystem, rom: CheckedRom, patch: ByteArray, info: PatchInfo, extra: Map<String, Any> = emptyMap()): InstalledGame {
        val patched = Patcher.apply(rom.bytes, patch)
        info.targetCrc?.let { check(crc32(patched) == it) }
        val dir = File(root, id).apply { mkdirs() }
        val ext = system.extensions.first()
        writeAtomic(File(dir, "original.$ext"), rom.bytes)
        writeAtomic(File(dir, "game.$ext"), patched)
        val game = InstalledGame(
            id, title, system, version, rom.crc.crcHex(), crc32(patched).crcHex(), dir,
            (extra["catalogId"] as? Int), extra["patchSha256"] as? String ?: "", extra["thumb"] as? String ?: "",
        )
        val json = JSONObject()
            .put("id", id).put("title", title).put("system", system.name).put("version", version)
            .put("sourceCrc", game.sourceCrc).put("targetCrc", game.targetCrc).put("format", info.format.name)
        extra.forEach { (k, v) -> json.put(k, v) }
        writeAtomic(File(dir, "game.json"), json.toString(2).toByteArray())
        return game
    }

    /** Removes the game, its kept original ROM and its saves. */
    fun delete(game: InstalledGame) { game.dir.deleteRecursively() }

    /**
     * Applies a newer patch to the kept original ROM. Saves stay where they are: in-game saves carry over,
     * old save states may not load with the new version.
     */
    fun update(game: InstalledGame, title: String, version: String, patch: ByteArray, info: PatchInfo, extra: Map<String, Any>): InstalledGame {
        val original = CheckedRom(game.originalFile.name, game.originalFile.readBytes(), headerRemoved = false)
        return install(game.id, title, version, game.system, original, patch, info, extra)
    }

    private fun read(dir: File): InstalledGame? = runCatching {
        val j = JSONObject(File(dir, "game.json").readText())
        InstalledGame(
            j.getString("id"), j.getString("title"), GameSystem.valueOf(j.getString("system")),
            j.optString("version"), j.getString("sourceCrc"), j.getString("targetCrc"), dir,
            j.optInt("catalogId", -1).takeIf { it >= 0 }, j.optString("patchSha256"), j.optString("thumb"),
        ).takeIf { it.gameFile.exists() }
    }.getOrNull()

    private fun writeAtomic(file: File, bytes: ByteArray) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeBytes(bytes)
        file.delete()
        tmp.renameTo(file)
    }

    companion object {
        const val DIR = "games"
        fun slug(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "game" }
    }
}
