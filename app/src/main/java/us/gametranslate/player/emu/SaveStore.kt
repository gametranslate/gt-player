package us.gametranslate.player.emu

import java.io.File

/** Per-game save data in [dir]: in-game SRAM, 4 save-state slots, and one undo backup. */
class SaveStore(private val dir: File) {
    init { dir.mkdirs() }

    val sramFile = File(dir, "game.srm")
    fun slotFile(slot: Int) = File(dir, "slot$slot.state")
    val undoFile = File(dir, "undo.state")

    fun readSram(): ByteArray? = sramFile.takeIf { it.exists() && it.length() > 0 }?.readBytes()
    fun writeSram(bytes: ByteArray) { if (bytes.isNotEmpty()) writeAtomic(sramFile, bytes) }

    fun writeAtomic(file: File, bytes: ByteArray) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }

    companion object {
        /** Installed games keep saves next to the game; loose test ROMs use filesDir/saves/<name>. */
        fun forRom(filesDir: File, rom: File): SaveStore =
            if (rom.parentFile?.parentFile?.name == GameLibrary.DIR) SaveStore(File(rom.parentFile, "saves"))
            else SaveStore(File(filesDir, "saves/" + rom.nameWithoutExtension))
    }
}
