package us.gametranslate.player.emu

/** Systems supported in v1, with the libretro core and screen aspect used for each. */
enum class GameSystem(
    val label: String,
    val extensions: Set<String>,
    val coreLib: String,
    /** Display aspect ratio (width / height) of the original screen. */
    val aspect: Float,
    val hasXY: Boolean,
    val hasLR: Boolean,
    val hasSelect: Boolean,
) {
    GBA("GBA", setOf("gba"), "libmgba_libretro_android.so", 3f / 2f, hasXY = false, hasLR = true, hasSelect = true),
    SNES("SNES", setOf("sfc", "smc"), "libsnes9x_libretro_android.so", 8f / 7f, hasXY = true, hasLR = true, hasSelect = true),
    NES("NES", setOf("nes"), "libfceumm_libretro_android.so", 8f / 7f, hasXY = false, hasLR = false, hasSelect = true),
    GB("GB", setOf("gb"), "libgambatte_libretro_android.so", 10f / 9f, hasXY = false, hasLR = false, hasSelect = true),
    GBC("GBC", setOf("gbc"), "libgambatte_libretro_android.so", 10f / 9f, hasXY = false, hasLR = false, hasSelect = true),
    WS("WS", setOf("ws"), "libmednafen_wswan_libretro_android.so", 14f / 9f, hasXY = false, hasLR = false, hasSelect = false),
    WSC("WSC", setOf("wsc"), "libmednafen_wswan_libretro_android.so", 14f / 9f, hasXY = false, hasLR = false, hasSelect = false);

    /** Core options so the picture matches [aspect]: SNES 256x224 shown 8:7 (Snes9x defaults to 4:3). */
    val coreOptions: Map<String, String>
        get() = when (this) {
            SNES -> mapOf("snes9x_aspect" to "uncorrected")
            NES -> mapOf("fceumm_aspect" to "8:7 PAR")
            else -> emptyMap()
        }

    companion object {
        fun fromFileName(name: String): GameSystem? {
            val ext = name.substringAfterLast('.', "").lowercase()
            return entries.firstOrNull { ext in it.extensions }
        }
    }
}
