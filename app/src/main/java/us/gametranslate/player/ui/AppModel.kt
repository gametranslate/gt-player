package us.gametranslate.player.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import us.gametranslate.player.catalog.CatalogGame
import us.gametranslate.player.catalog.CatalogRepository
import us.gametranslate.player.emu.GameLibrary
import us.gametranslate.player.emu.InstalledGame
import us.gametranslate.player.patch.Patcher
import us.gametranslate.player.patch.crc32
import us.gametranslate.player.patch.crcHex

/** App-wide state shared by the Library, My games and Settings tabs. */
class AppModel(context: Context) {
    val repo = CatalogRepository(context)
    val library = GameLibrary(context)

    var catalog by mutableStateOf(repo.cached())
        private set
    var installed by mutableStateOf(library.list())
        private set
    /** Shown under the header when the last refresh failed. */
    var offline by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    /** Game ids being updated right now. */
    var updating by mutableStateOf(emptySet<String>())
        private set

    suspend fun refresh() {
        if (loading) return
        loading = true
        val r = withContext(Dispatchers.IO) { runCatching { repo.refresh() } }
        r.onSuccess { catalog = it; offline = null }
            .onFailure { offline = if (catalog.isEmpty()) "Could not reach gametranslate.us. Check your connection and try again."
                else "Offline. Showing the list from your last visit." }
        loading = false
    }

    fun reloadInstalled() { installed = library.list() }

    fun installedFor(g: CatalogGame): InstalledGame? = installed.firstOrNull { it.catalogId == g.id }

    /** The newer catalog entry for [game], when the site has a different patch than the one installed. */
    fun updateFor(game: InstalledGame): CatalogGame? {
        val id = game.catalogId ?: return null
        val c = catalog.firstOrNull { it.id == id } ?: return null
        return c.takeIf { game.patchSha256.isNotEmpty() && it.patchSha256 != game.patchSha256 }
    }

    /** Re-patches from the kept original ROM. Returns an error message, or null when done. */
    suspend fun applyUpdate(game: InstalledGame, c: CatalogGame): String? {
        updating = updating + game.id
        val msg = withContext(Dispatchers.IO) {
            runCatching {
                val original = game.originalFile.readBytes()
                if (c.romCrc.isNotEmpty() && crc32(original).crcHex() != c.romCrc) {
                    return@runCatching "This update needs a different ROM version. Open the game in the Library and add your ROM again."
                }
                val bytes = repo.patchBytes(c)
                library.update(game, c.name, c.version, bytes, Patcher.info(bytes), CatalogPatch(repo, c).extra)
                null
            }.getOrElse { "Update failed: ${it.message ?: it.javaClass.simpleName}" }
        }
        updating = updating - game.id
        reloadInstalled()
        return msg
    }

    fun remove(game: InstalledGame) { library.delete(game); reloadInstalled() }
}
