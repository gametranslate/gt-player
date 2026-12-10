package us.gametranslate.player.patch

import java.util.zip.CRC32

/** Errors carry a short English message shown to the player. */
class PatchException(message: String) : Exception(message)

enum class PatchFormat { BPS, UPS, IPS }

/** What a patch says about itself before it is applied. IPS has no sizes or checksums. */
data class PatchInfo(
    val format: PatchFormat,
    val sourceSize: Long? = null,
    val targetSize: Long? = null,
    val sourceCrc: Long? = null,
    val targetCrc: Long? = null,
)

fun crc32(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size - offset): Long =
    CRC32().apply { update(bytes, offset, length) }.value

fun Long.crcHex(): String = "%08X".format(this)

/** BPS / UPS / IPS patching. Pure Kotlin, no Android dependencies, so it is unit-tested on the JVM. */
object Patcher {

    fun detect(patch: ByteArray): PatchFormat = when {
        patch.startsWith("BPS1") -> PatchFormat.BPS
        patch.startsWith("UPS1") -> PatchFormat.UPS
        patch.startsWith("PATCH") -> PatchFormat.IPS
        else -> throw PatchException("Unknown patch format")
    }

    fun info(patch: ByteArray): PatchInfo = when (detect(patch)) {
        PatchFormat.BPS, PatchFormat.UPS -> {
            if (patch.size < 4 + 12) throw PatchException("Patch file is too short")
            val r = Reader(patch, 4)
            val src = r.number(); val dst = r.number()
            PatchInfo(detect(patch), src, dst, patch.u32le(patch.size - 12), patch.u32le(patch.size - 8))
        }
        PatchFormat.IPS -> PatchInfo(PatchFormat.IPS)
    }

    /** Applies [patch] to [source]. BPS/UPS check the source, target and patch checksums. */
    fun apply(source: ByteArray, patch: ByteArray): ByteArray = when (detect(patch)) {
        PatchFormat.BPS -> applyBps(source, patch)
        PatchFormat.UPS -> applyUps(source, patch)
        PatchFormat.IPS -> applyIps(source, patch)
    }

    private fun checkFooter(source: ByteArray, patch: ByteArray) {
        if (crc32(patch, 0, patch.size - 4) != patch.u32le(patch.size - 4)) throw PatchException("Patch file is damaged")
        if (crc32(source) != patch.u32le(patch.size - 12)) throw PatchException("This patch is for a different ROM")
    }

    private fun checkTarget(target: ByteArray, patch: ByteArray) {
        if (crc32(target) != patch.u32le(patch.size - 8)) throw PatchException("Patched game failed its checksum")
    }

    private fun applyBps(source: ByteArray, patch: ByteArray): ByteArray {
        checkFooter(source, patch)
        val r = Reader(patch, 4)
        val srcSize = r.number(); val dstSize = r.number(); val metaSize = r.number()
        if (srcSize != source.size.toLong()) throw PatchException("This patch is for a different ROM")
        if (dstSize > Int.MAX_VALUE) throw PatchException("Patch target is too large")
        r.pos += metaSize.toInt()
        val out = ByteArray(dstSize.toInt())
        val end = patch.size - 12
        var outPos = 0; var srcRel = 0; var dstRel = 0
        while (r.pos < end) {
            val n = r.number()
            val len = ((n ushr 2) + 1).toInt()
            if (outPos + len > out.size) throw PatchException("Patch file is damaged")
            when ((n and 3).toInt()) {
                0 -> { // SourceRead
                    if (outPos + len > source.size) throw PatchException("Patch file is damaged")
                    System.arraycopy(source, outPos, out, outPos, len); outPos += len
                }
                1 -> { // TargetRead
                    if (r.pos + len > end) throw PatchException("Patch file is damaged")
                    System.arraycopy(patch, r.pos, out, outPos, len); r.pos += len; outPos += len
                }
                2 -> { // SourceCopy
                    srcRel += r.signed()
                    if (srcRel < 0 || srcRel + len > source.size) throw PatchException("Patch file is damaged")
                    System.arraycopy(source, srcRel, out, outPos, len); srcRel += len; outPos += len
                }
                else -> { // TargetCopy: may overlap, copy byte by byte
                    dstRel += r.signed()
                    if (dstRel < 0) throw PatchException("Patch file is damaged")
                    repeat(len) { out[outPos++] = out[dstRel++] }
                }
            }
        }
        checkTarget(out, patch)
        return out
    }

    private fun applyUps(source: ByteArray, patch: ByteArray): ByteArray {
        checkFooter(source, patch)
        val r = Reader(patch, 4)
        val srcSize = r.number(); val dstSize = r.number()
        if (srcSize != source.size.toLong()) throw PatchException("This patch is for a different ROM")
        val out = ByteArray(dstSize.toInt())
        System.arraycopy(source, 0, out, 0, minOf(source.size, out.size))
        val end = patch.size - 12
        var pos = 0
        while (r.pos < end) {
            pos += r.number().toInt()
            while (r.pos < end) {
                val x = patch[r.pos++]
                if (x.toInt() == 0) { pos++; break }
                if (pos < out.size) out[pos] = (out[pos].toInt() xor x.toInt()).toByte()
                pos++
            }
        }
        checkTarget(out, patch)
        return out
    }

    private fun applyIps(source: ByteArray, patch: ByteArray): ByteArray {
        var out = source.copyOf()
        var p = 5
        fun need(n: Int) { if (p + n > patch.size) throw PatchException("Patch file is damaged") }
        while (true) {
            need(3)
            if (patch[p] == 'E'.code.toByte() && patch[p + 1] == 'O'.code.toByte() && patch[p + 2] == 'F'.code.toByte()) {
                p += 3
                if (p + 3 <= patch.size) { // optional truncation
                    val newSize = patch.u24be(p)
                    out = out.copyOf(newSize)
                }
                return out
            }
            val offset = patch.u24be(p); p += 3
            need(2)
            var size = patch.u16be(p); p += 2
            if (size == 0) {
                need(3)
                size = patch.u16be(p)
                val value = patch[p + 2]; p += 3
                if (offset + size > out.size) out = out.copyOf(offset + size)
                out.fill(value, offset, offset + size)
            } else {
                need(size)
                if (offset + size > out.size) out = out.copyOf(offset + size)
                System.arraycopy(patch, p, out, offset, size); p += size
            }
        }
    }

    private class Reader(val data: ByteArray, var pos: Int) {
        fun number(): Long {
            var result = 0L; var shift = 1L
            while (true) {
                if (pos >= data.size) throw PatchException("Patch file is damaged")
                val x = data[pos++].toInt() and 0xFF
                result += (x and 0x7F) * shift
                if (x and 0x80 != 0) return result
                shift = shift shl 7
                result += shift
            }
        }
        fun signed(): Int { val n = number(); val v = (n ushr 1).toInt(); return if (n and 1L != 0L) -v else v }
    }
}

private fun ByteArray.startsWith(s: String) = size >= s.length && s.indices.all { this[it] == s[it].code.toByte() }
private fun ByteArray.u32le(i: Int): Long =
    (this[i].toLong() and 0xFF) or ((this[i + 1].toLong() and 0xFF) shl 8) or
        ((this[i + 2].toLong() and 0xFF) shl 16) or ((this[i + 3].toLong() and 0xFF) shl 24)
private fun ByteArray.u24be(i: Int): Int =
    ((this[i].toInt() and 0xFF) shl 16) or ((this[i + 1].toInt() and 0xFF) shl 8) or (this[i + 2].toInt() and 0xFF)
private fun ByteArray.u16be(i: Int): Int = ((this[i].toInt() and 0xFF) shl 8) or (this[i + 1].toInt() and 0xFF)
