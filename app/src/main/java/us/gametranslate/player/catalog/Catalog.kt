package us.gametranslate.player.catalog

import android.content.Context
import org.json.JSONObject
import us.gametranslate.player.emu.GameSystem
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** One translation from GET /wp-json/gt/v1/app-catalog. */
data class CatalogGame(
    val id: Int,
    val name: String,
    val title: String,
    val version: String,
    val system: GameSystem,
    val thumb: String,
    val link: String,
    val date: String,
    val romCrc: String,
    val romSize: Long,
    val romName: String,
    val patchFormat: String,
    val targetCrc: String,
    val patchSize: Long,
    val patchSha256: String,
    val patchUrl: String,
)

/**
 * Reads the catalog and patch files from gametranslate.us. Plain HttpURLConnection: no extra libraries,
 * no tracking. The last good catalog is kept on the phone so the library still shows offline.
 */
class CatalogRepository(private val context: Context) {

    private val cacheFile = File(context.filesDir, "catalog.json")
    private val patchDir = File(context.cacheDir, "patches").apply { mkdirs() }

    val baseUrl: String
        get() = ServerConfig.baseUrl(context)

    fun cached(): List<CatalogGame> = runCatching { parse(cacheFile.readText()) }.getOrDefault(emptyList())

    /** Downloads the catalog; on success it replaces the cached copy. */
    fun refresh(): List<CatalogGame> {
        val text = String(get("$baseUrl/wp-json/gt/v1/app-catalog", MAX_CATALOG), Charsets.UTF_8)
        val games = parse(text)
        cacheFile.writeText(text)
        return games
    }

    /** Downloads (or reuses) the patch file and checks its size and SHA-256 against the catalog. */
    fun patchBytes(game: CatalogGame): ByteArray {
        val cached = File(patchDir, "${game.id}-${game.patchSha256.take(16)}.${game.patchFormat}")
        if (cached.exists()) {
            val b = cached.readBytes()
            if (sha256(b) == game.patchSha256) return b
            cached.delete()
        }
        val url = if (game.patchUrl.startsWith("http")) game.patchUrl else baseUrl + game.patchUrl
        val bytes = get(url, maxOf(game.patchSize, 1) + 1)
        if (bytes.size.toLong() != game.patchSize || sha256(bytes) != game.patchSha256) {
            throw IOException("The downloaded patch did not match. Refresh the list and try again.")
        }
        patchDir.listFiles()?.filter { it.name.startsWith("${game.id}-") }?.forEach { it.delete() }
        cached.writeBytes(bytes)
        return bytes
    }

    private fun get(url: String, maxBytes: Long): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        c.setRequestProperty("Accept", "application/json, application/octet-stream")
        c.setRequestProperty("User-Agent", "GTPlayer/${appVersion()}")
        try {
            val code = c.responseCode
            if (code != 200) {
                val msg = runCatching { JSONObject(c.errorStream.bufferedReader().readText()).optString("message") }.getOrNull()
                throw IOException(msg?.takeIf { it.isNotBlank() } ?: "Server answered $code")
            }
            c.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val n = input.read(buf); if (n < 0) break
                    total += n
                    if (total > maxBytes) throw IOException("Download is larger than expected")
                    out.write(buf, 0, n)
                }
                return out.toByteArray()
            }
        } finally {
            c.disconnect()
        }
    }

    private fun appVersion(): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "0"

    companion object {
        private const val MAX_CATALOG = 8L * 1024 * 1024

        fun sha256(b: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

        private val SYSTEMS = mapOf(
            "gba" to GameSystem.GBA, "snes" to GameSystem.SNES, "nes" to GameSystem.NES,
            "gb" to GameSystem.GB, "gbc" to GameSystem.GBC, "ws" to GameSystem.WS, "wsc" to GameSystem.WSC,
        )

        /** Unknown systems or formats are skipped, so an older app keeps working with a newer site. */
        fun parse(text: String): List<CatalogGame> {
            val arr = JSONObject(text).getJSONArray("games")
            return (0 until arr.length()).mapNotNull { i ->
                runCatching {
                    val g = arr.getJSONObject(i)
                    val rom = g.getJSONObject("rom")
                    val p = g.getJSONObject("patch")
                    val fmt = p.getString("format").lowercase()
                    require(fmt in setOf("bps", "ups", "ips"))
                    CatalogGame(
                        id = g.getInt("id"),
                        name = g.getString("name"),
                        title = g.optString("title"),
                        version = g.optString("version"),
                        system = SYSTEMS.getValue(g.getString("system")),
                        thumb = g.optString("thumb"),
                        link = g.optString("link"),
                        date = g.optString("date"),
                        romCrc = rom.optString("crc32").uppercase(),
                        romSize = rom.optLong("size"),
                        romName = rom.optString("name"),
                        patchFormat = fmt,
                        targetCrc = p.optString("target_crc32").uppercase(),
                        patchSize = p.getLong("size"),
                        patchSha256 = p.getString("sha256").lowercase(),
                        patchUrl = p.getString("url"),
                    )
                }.getOrNull()
            }
        }
    }
}

/** The site address. Release builds always use gametranslate.us; debug builds can point at a local test site. */
object ServerConfig {
    const val DEFAULT = "https://gametranslate.us"
    private const val PREF = "server"

    fun baseUrl(context: Context): String =
        if (isDebuggable(context)) context.getSharedPreferences("dev", 0).getString(PREF, null) ?: DEFAULT else DEFAULT

    fun setDebugOverride(context: Context, url: String?) {
        if (!isDebuggable(context)) return
        context.getSharedPreferences("dev", 0).edit().apply {
            if (url.isNullOrBlank()) remove(PREF) else putString(PREF, url.trimEnd('/'))
        }.apply()
    }

    private fun isDebuggable(context: Context) =
        context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
}
