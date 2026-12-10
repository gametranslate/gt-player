package us.gametranslate.player.play

import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.swordfish.libretrodroid.GLRetroView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import us.gametranslate.player.emu.SaveStore

/** Input, fast forward, save/load with one-step undo. All UI state is Compose state. */
class PlayerController(
    private val view: GLRetroView,
    private val saves: SaveStore,
    private val scope: CoroutineScope,
) {
    data class Notice(val text: String, val canUndo: Boolean, val id: Long = System.nanoTime())

    var slot by mutableIntStateOf(1)
    var fastForward by mutableStateOf(false)
        private set
    /** Speed used while fast forward is on (2..10). */
    var fastSpeed by mutableIntStateOf(2)
        private set

    /** Changes the speed; applies at once if fast forward is on. */
    fun changeFastSpeed(s: Int) {
        fastSpeed = s.coerceIn(2, 10)
        if (fastForward) view.frameSpeed = fastSpeed
    }
    var notice by mutableStateOf<Notice?>(null)
        private set

    /** FPS counter: frames drawn in the last second, shown when [showFps] is on. */
    var showFps by mutableStateOf(false)
    var fps by mutableIntStateOf(0)
        private set
    private val frames = java.util.concurrent.atomic.AtomicInteger()
    fun onFrame() { frames.incrementAndGet() }
    fun tickFps() { fps = frames.getAndSet(0) }

    private companion object { const val MIN_PRESS_MS = 60L }

    private var undo: (suspend () -> Unit)? = null
    private var noticeJob: Job? = null

    private val downAt = HashMap<Int, Long>()

    /** A very quick tap is held for at least [MIN_PRESS_MS] so the core sees it on a few frames. */
    fun key(keyCode: Int, down: Boolean) {
        if (down) {
            downAt[keyCode] = SystemClock.uptimeMillis()
            view.sendKeyEvent(KeyEvent.ACTION_DOWN, keyCode)
            return
        }
        val since = downAt[keyCode] ?: 0L
        val wait = MIN_PRESS_MS - (SystemClock.uptimeMillis() - since)
        if (wait <= 0) { view.sendKeyEvent(KeyEvent.ACTION_UP, keyCode); return }
        scope.launch {
            delay(wait)
            if (downAt[keyCode] == since) view.sendKeyEvent(KeyEvent.ACTION_UP, keyCode)
        }
    }

    fun dpad(x: Float, y: Float) = view.sendMotionEvent(GLRetroView.MOTION_SOURCE_DPAD, x, y)

    fun toggleFastForward() {
        fastForward = !fastForward
        view.frameSpeed = if (fastForward) fastSpeed else 1
    }

    /** Tap to save. The previous content of the slot is kept so the save can be undone. */
    fun save() = scope.launch {
        val s = slot
        val file = saves.slotFile(s)
        val previous = withContext(Dispatchers.IO) { file.takeIf { it.exists() }?.readBytes() }
        val state = withContext(Dispatchers.Default) { view.serializeState() }
        withContext(Dispatchers.IO) { saves.writeAtomic(file, state) }
        undo = {
            withContext(Dispatchers.IO) { if (previous != null) saves.writeAtomic(file, previous) else file.delete() }
            show("Save undone", false)
        }
        show("Saved to slot $s", true)
    }

    /** Called after the 0.5 s hold. The current game is backed up first so the load can be undone. */
    fun load() = scope.launch {
        val s = slot
        val file = saves.slotFile(s)
        val bytes = withContext(Dispatchers.IO) { file.takeIf { it.exists() }?.readBytes() }
        if (bytes == null) { show("Slot $s is empty", false); return@launch }
        val backup = withContext(Dispatchers.Default) { view.serializeState() }
        withContext(Dispatchers.IO) { saves.writeAtomic(saves.undoFile, backup) }
        val ok = withContext(Dispatchers.Default) { view.unserializeState(bytes) }
        if (!ok) { show("Could not load slot $s", false); return@launch }
        undo = {
            withContext(Dispatchers.Default) { view.unserializeState(backup) }
            show("Load undone", false)
        }
        show("Loaded slot $s", true)
    }

    fun undoLast() = scope.launch {
        val u = undo ?: return@launch
        undo = null
        u()
    }

    fun reset() { view.reset(); show("Game reset", false) }

    private fun show(text: String, canUndo: Boolean) {
        if (!canUndo) undo = null
        notice = Notice(text, canUndo)
        noticeJob?.cancel()
        noticeJob = scope.launch {
            delay(5_000)
            notice = null
            undo = null
        }
    }
}
