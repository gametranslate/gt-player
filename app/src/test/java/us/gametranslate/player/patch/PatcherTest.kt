package us.gametranslate.player.patch

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PatcherTest {
    private fun res(name: String): ByteArray =
        javaClass.classLoader!!.getResourceAsStream("patches/$name")!!.readBytes()

    private val source = res("source.bin")
    private val target = res("target.bin")

    @Test fun bps_allFourActions() = assertArrayEquals(target, Patcher.apply(source, res("test.bps")))
    @Test fun ups() = assertArrayEquals(target, Patcher.apply(source, res("test.ups")))
    @Test fun ips_growsFile() = assertArrayEquals(target, Patcher.apply(source, res("test.ips")))
    @Test fun ips_rle() = assertArrayEquals(res("rle_target.bin"), Patcher.apply(source, res("rle.ips")))

    @Test fun bps_info() {
        val info = Patcher.info(res("test.bps"))
        assertEquals(PatchFormat.BPS, info.format)
        assertEquals(source.size.toLong(), info.sourceSize)
        assertEquals(crc32(source), info.sourceCrc)
        assertEquals(crc32(target), info.targetCrc)
    }

    @Test fun bps_wrongSourceRejected() {
        val wrong = source.copyOf().also { it[0] = (it[0] + 1).toByte() }
        val e = assertThrows(PatchException::class.java) { Patcher.apply(wrong, res("test.bps")) }
        assertTrue(e.message!!.contains("different ROM"))
    }

    @Test fun ups_damagedPatchRejected() {
        val p = res("test.ups").also { it[20] = (it[20] + 1).toByte() }
        assertThrows(PatchException::class.java) { Patcher.apply(source, p) }
    }

    @Test fun unknownFormat() {
        assertThrows(PatchException::class.java) { Patcher.detect("HELLO".toByteArray()) }
    }

    @Test fun snesHeaderRemoved() {
        val withHeader = ByteArray(512) + source.copyOf(1024 * 4)
        val rom = CheckedRom.of("x.sfc", withHeader, isSnes = true)
        assertTrue(rom.headerRemoved)
        assertEquals(1024 * 4, rom.size)
        val gba = CheckedRom.of("x.gba", withHeader, isSnes = false)
        assertEquals(withHeader.size, gba.size)
    }

    @Test fun romMatch() {
        val rom = CheckedRom.of("x", source, false)
        assertEquals(RomMatch.Match, RomCheck.match(rom, crc32(source), source.size.toLong()))
        assertTrue(RomCheck.match(rom, 1L, null) is RomMatch.Mismatch)
        assertEquals(RomMatch.Unknown, RomCheck.match(rom, null, null))
    }
}
