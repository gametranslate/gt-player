package us.gametranslate.player

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import us.gametranslate.player.play.PlayerActivity
import us.gametranslate.player.catalog.ServerConfig
import java.io.File
import us.gametranslate.player.ui.GtTheme
import us.gametranslate.player.ui.AppModel
import us.gametranslate.player.ui.AppShell
import androidx.compose.runtime.remember

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // Debug builds only: `adb shell am start -n us.gametranslate.player/.MainActivity --es rom roms/x.sfc`
        // opens a ROM already copied into app storage, for automated emulator checks.
        val debuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (debuggable && intent.hasExtra("server")) ServerConfig.setDebugOverride(this, intent.getStringExtra("server"))
        intent.getStringExtra("rom")?.takeIf { debuggable && savedInstanceState == null }?.let {
            startActivity(PlayerActivity.intent(this, File(filesDir, it)))
        }
        setContent {
            GtTheme {
                val model = remember { AppModel(applicationContext) }
                AppShell(model, onPlay = { game -> startActivity(PlayerActivity.intent(this, game.gameFile)) })
            }
        }
    }
}
