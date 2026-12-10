package us.gametranslate.player.patch

import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Real-world check against ROMs kept only on the developer's PC (never committed).
 * Set GT_LOCAL_ROMS to a folder with Gokinjo-Boukentai-Japan.sfc and Gokinjo_Boukentai_EN_v1.0.8.bps; skipped otherwise.
 */
class LocalRomPatchTest {
    @Test fun gokinjoBoukentaiBps() {
        val dir = System.getenv("GT_LOCAL_ROMS")?.let(::File)
        val rom = dir?.let { File(it, "Gokinjo-Boukentai-Japan.sfc") }
        val patch = dir?.let { File(it, "Gokinjo_Boukentai_EN_v1.0.8.bps") }
        assumeTrue(rom?.exists() == true && patch?.exists() == true)
        val p = patch!!.readBytes()
        val info = Patcher.info(p)
        val checked = CheckedRom.of(rom!!.name, rom.readBytes(), isSnes = true)
        assertEquals(RomMatch.Match, RomCheck.match(checked, info.sourceCrc, info.sourceSize))
        val out = Patcher.apply(checked.bytes, p)
        assertEquals(info.targetSize, out.size.toLong())
        assertEquals(info.targetCrc, crc32(out))
        assertEquals("B821BC20", crc32(out).crcHex())
    }
}
