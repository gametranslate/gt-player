package us.gametranslate.player.play

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.swordfish.libretrodroid.GLRetroView
import com.swordfish.libretrodroid.GLRetroViewData
import com.swordfish.libretrodroid.ShaderConfig
import com.swordfish.libretrodroid.Variable
import kotlinx.coroutines.launch
import us.gametranslate.player.emu.GameSystem
import us.gametranslate.player.emu.SaveStore
import us.gametranslate.player.emu.AppSettings
import us.gametranslate.player.ui.GtTheme
import java.io.File

/** Landscape play screen: one libretro core + one game per activity instance. */
class PlayerActivity : ComponentActivity() {

    private lateinit var retroView: GLRetroView
    private lateinit var saves: SaveStore
    private lateinit var controller: PlayerController
    private var gameReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        hideSystemBars()

        val romPath = intent.getStringExtra(EXTRA_ROM)
        val rom = romPath?.let(::File)
        val system = rom?.let { GameSystem.fromFileName(it.name) }
        if (rom == null || !rom.exists() || system == null) {
            Toast.makeText(this, "Game file not found", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        saves = SaveStore.forRom(filesDir, rom)
        val sysDir = File(filesDir, "system").apply { mkdirs() }
        val data = GLRetroViewData(this).apply {
            coreFilePath = File(applicationInfo.nativeLibraryDir, system.coreLib).absolutePath
            gameFilePath = rom.absolutePath
            systemDirectory = sysDir.absolutePath
            savesDirectory = saves.sramFile.parentFile!!.absolutePath
            saveRAMState = saves.readSram()
            shader = ShaderConfig.Sharp
            variables = system.coreOptions.map { (k, v) -> Variable(k, v) }.toTypedArray()
            preferLowLatencyAudio = true
            rumbleEventsEnabled = false
        }
        retroView = GLRetroView(this, data)
        lifecycle.addObserver(retroView)
        controller = PlayerController(retroView, saves, lifecycleScope)

        lifecycleScope.launch {
            retroView.getGLRetroEvents().collect {
                if (it is GLRetroView.GLRetroEvents.SurfaceCreated) gameReady = true
                else if (it is GLRetroView.GLRetroEvents.FrameRendered) controller.onFrame()
            }
        }
        lifecycleScope.launch {
            retroView.getGLRetroErrors().collect { code ->
                val msg = when (code) {
                    GLRetroView.ERROR_LOAD_LIBRARY -> "Could not load the emulator core"
                    GLRetroView.ERROR_LOAD_GAME -> "Could not load this game file"
                    GLRetroView.ERROR_GL_NOT_COMPATIBLE -> "This device's graphics are not supported"
                    else -> "Emulator error ($code)"
                }
                Toast.makeText(this@PlayerActivity, msg, Toast.LENGTH_LONG).show()
                finish()
            }
        }

        val settings = AppSettings(this)
        controller.changeFastSpeed(settings.fastSpeed)
        controller.showFps = settings.showFps
        lifecycleScope.launch {
            while (true) { kotlinx.coroutines.delay(1000); controller.tickFps() }
        }
        setContent {
            GtTheme {
                PlayerScreen(
                    system = system,
                    retroView = retroView,
                    controller = controller,
                    onQuit = { finish() },
                    store = LayoutStore(this),
                    opacity = settings.controlsOpacity,
                    haptics = settings.haptics,
                    onFastSpeed = { settings.fastSpeed = it },
                    onShowFps = { settings.showFps = it },
                )
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // The GL thread is paused by now, so read SRAM directly on this thread.
        if (gameReady) {
            runCatching { saves.writeSram(retroView.serializeSRAM(useEmulationThread = false)) }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    // Hardware keys (Bluetooth pads, emulator keyboard) go to the core when the view has no focus.
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean =
        if (::retroView.isInitialized && retroView.onKeyDown(keyCode, event)) true else super.onKeyDown(keyCode, event)

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        if (::retroView.isInitialized && retroView.onKeyUp(keyCode, event)) true else super.onKeyUp(keyCode, event)

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    companion object {
        const val EXTRA_ROM = "rom"

        fun intent(context: Context, rom: File) =
            Intent(context, PlayerActivity::class.java).putExtra(EXTRA_ROM, rom.absolutePath)
    }
}
