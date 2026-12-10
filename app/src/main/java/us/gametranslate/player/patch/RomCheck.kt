package us.gametranslate.player.patch

/**
 * A ROM as read from the player's file, with a SNES copier header removed when present.
 * The header rule follows HANDOFF: SNES file whose size % 1024 == 512.
 */
class CheckedRom(val name: String, val bytes: ByteArray, val headerRemoved: Boolean) {
    val crc: Long = crc32(bytes)
    val size: Int get() = bytes.size

    companion object {
        fun of(name: String, raw: ByteArray, isSnes: Boolean): CheckedRom =
            if (isSnes && raw.size % 1024 == 512) CheckedRom(name, raw.copyOfRange(512, raw.size), true)
            else CheckedRom(name, raw, false)
    }
}

sealed interface RomMatch {
    data object Match : RomMatch
    /** IPS patches carry no checksum; without a catalog entry the ROM cannot be verified. */
    data object Unknown : RomMatch
    data class Mismatch(val expectedCrc: Long?, val expectedSize: Long?) : RomMatch
}

object RomCheck {
    fun match(rom: CheckedRom, expectedCrc: Long?, expectedSize: Long?): RomMatch = when {
        expectedCrc == null && expectedSize == null -> RomMatch.Unknown
        expectedCrc != null && expectedCrc != rom.crc -> RomMatch.Mismatch(expectedCrc, expectedSize)
        expectedSize != null && expectedSize != rom.size.toLong() -> RomMatch.Mismatch(expectedCrc, expectedSize)
        else -> RomMatch.Match
    }
}
