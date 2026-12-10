package us.gametranslate.player.ui

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import us.gametranslate.player.BuildInfo
import us.gametranslate.player.catalog.ServerConfig
import us.gametranslate.player.emu.AppSettings
import us.gametranslate.player.emu.RomStore
import us.gametranslate.player.emu.SaveBackup
import us.gametranslate.player.play.PlayerActivity
import us.gametranslate.player.play.ControllerTheme
import us.gametranslate.player.play.LayoutStore
import us.gametranslate.player.play.ThemeSwatch
import androidx.compose.foundation.layout.height
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsTab(model: AppModel, onOfflinePatch: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    val settings = remember { AppSettings(context) }
    var opacity by remember { mutableFloatStateOf(settings.controlsOpacity) }
    var haptics by remember { mutableStateOf(settings.haptics) }
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var showLicenses by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { u ->
        u ?: return@rememberLauncherForActivityResult
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { SaveBackup.export(context, u) } }
            toast(r.fold({ "Backed up ${it.files} save files" }, { "Backup failed: ${it.message}" }))
        }
    }
    val layouts = remember { LayoutStore(context) }
    var themeId by remember { mutableStateOf(layouts.themeId) }
    var confirmResetLayouts by remember { mutableStateOf(false) }
    val exportLayouts = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        u ?: return@rememberLauncherForActivityResult
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(u, "wt")!!.use { it.write(layouts.export().toByteArray()) } }
            }
            toast(r.fold({ "Layouts exported" }, { "Export failed: ${it.message}" }))
        }
    }
    val importLayouts = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u ?: return@rememberLauncherForActivityResult
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(u)!!.use { s ->
                        val b = s.readBytes(); require(b.size < 256 * 1024) { "File too large" }; String(b)
                    }
                    layouts.import(text)
                }
            }
            themeId = layouts.themeId
            toast(r.fold({ "Imported layouts for $it systems" }, { "Import failed: ${it.message}" }))
        }
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> restoreUri = u }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u ?: return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { RomStore(context).import(u) } }
            busy = false
            when (val x = r.getOrNull()) {
                is RomStore.ImportResult.Ok -> context.startActivity(PlayerActivity.intent(context, x.file))
                is RomStore.ImportResult.Unsupported -> toast("Not a supported game file: ${x.name}")
                null -> toast("Could not read that file")
            }
        }
    }

    PixelHeading("CONTROLS", modifier = Modifier.padding(top = 4.dp))
    Section {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("On-screen controls", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("${(opacity * 100).toInt()}%", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = GtColors.Gold)
        }
        Slider(
            value = opacity, onValueChange = { opacity = it }, onValueChangeFinished = { settings.controlsOpacity = opacity },
            valueRange = 0.3f..1f, steps = 6,
            colors = SliderDefaults.colors(thumbColor = GtColors.Yellow, activeTrackColor = GtColors.Gold,
                inactiveTrackColor = GtColors.Panel2, activeTickColor = GtColors.OnYellow, inactiveTickColor = GtColors.GoldDim),
        )
        Text("Lower it to see more of the game behind the buttons.", fontSize = 12.sp, color = GtColors.TextSub)
        var fast by remember { mutableStateOf(settings.fastSpeed) }
        Text("Fast forward speed", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AppSettings.FAST_SPEEDS.forEach { sp ->
                val on = fast == sp
                androidx.compose.foundation.layout.Box(
                    Modifier.weight(1f).height(40.dp).clip(R8)
                        .background(if (on) GtColors.Yellow else GtColors.Panel2)
                        .border(2.dp, if (on) GtColors.OnYellow else GtColors.GoldDim, R8)
                        .clickable { fast = sp; settings.fastSpeed = sp },
                    contentAlignment = Alignment.Center,
                ) { Text("×$sp", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = if (on) GtColors.OnYellow else GtColors.Cream) }
            }
        }
        Text("The Fast forward button runs the game at this speed. You can change it in the game menu too.",
            fontSize = 12.sp, lineHeight = 17.sp, color = GtColors.TextSub)
        var fpsOn by remember { mutableStateOf(settings.showFps) }
        ToggleRow("Show FPS", "Frames per second in the corner of the game screen.", fpsOn) { fpsOn = it; settings.showFps = it }
        ToggleRow("Vibrate on press", "A short buzz when you touch a game button.", haptics) { haptics = it; settings.haptics = it }
    }

    PixelHeading("CONTROLLER THEME", modifier = Modifier.padding(top = 4.dp))
    Section {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControllerTheme.all.forEach { th ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemeSwatch(th, th.id == themeId, Modifier.fillMaxWidth().height(48.dp)) { themeId = th.id; layouts.themeId = th.id }
                    Text(th.name, fontSize = 11.sp, fontWeight = if (th.id == themeId) FontWeight.Bold else FontWeight.Normal,
                        color = if (th.id == themeId) GtColors.Cream else GtColors.TextSub, maxLines = 1)
                }
            }
        }
        Text("To move or resize buttons, start a game, open the menu and choose Edit layout. Each system keeps its own layout.",
            fontSize = 12.sp, lineHeight = 17.sp, color = GtColors.TextSub)
        SecondaryButton("Export layouts", icon = Glyph.Save) { exportLayouts.launch("gt-player-layouts.json") }
        SecondaryButton("Import layouts", icon = Glyph.Load) { importLayouts.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
        SecondaryButton("Reset layouts") { confirmResetLayouts = true }
    }

    PixelHeading("SAVES", modifier = Modifier.padding(top = 4.dp))
    Section {
        Text("In-game saves and save states stay on this phone. Back them up to a file you keep, for a new phone or a reinstall.",
            fontSize = 14.sp, lineHeight = 20.sp, color = GtColors.TextSub)
        SecondaryButton("Back up saves", icon = Glyph.Save) {
            backup.launch("gt-player-saves-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + ".zip")
        }
        SecondaryButton("Restore saves", icon = Glyph.Load) { restore.launch(arrayOf("application/zip", "application/octet-stream")) }
    }

    PixelHeading("GAMEPAD", modifier = Modifier.padding(top = 4.dp))
    Section {
        Text("Bluetooth and USB gamepads work as soon as they are connected. Pair the pad in Android settings, then start a game.",
            fontSize = 14.sp, lineHeight = 20.sp, color = GtColors.TextSub)
    }

    PixelHeading("TOOLS", modifier = Modifier.padding(top = 4.dp))
    Section {
        SecondaryButton("Patch a game from a file", icon = Glyph.Plus, onClick = onOfflinePatch)
        SecondaryButton(if (busy) "Opening…" else "Open a game file (no patch)", icon = Glyph.Play, enabled = !busy) {
            openFile.launch(arrayOf("*/*"))
        }
    }

    PixelHeading("ABOUT", modifier = Modifier.padding(top = 4.dp))
    Section {
        InfoRow("App version", BuildInfo.versionName(context))
        InfoRow("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        if (model.repo.baseUrl != ServerConfig.DEFAULT) InfoRow("Site (test build)", model.repo.baseUrl)
        LinkRow("gametranslate.us") { uri.openUri("https://gametranslate.us/") }
        LinkRow("Forum") { uri.openUri("https://gametranslate.us/community/") }
        LinkRow("Open source licenses") { showLicenses = true }
        Text("Free, no ads, no tracking.", fontSize = 12.sp, color = GtColors.TextSub)
    }
    FootNote("No ROMs inside. You add your own copy.")

    restoreUri?.let { u ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            containerColor = GtColors.Panel, titleContentColor = GtColors.Cream, textContentColor = GtColors.TextSub,
            title = { Text("Restore saves?") },
            text = { Text("Saves in the backup replace the saves on this phone for the same games. Games that are not installed are skipped.") },
            confirmButton = {
                TextButton({
                    restoreUri = null
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { runCatching { SaveBackup.restore(context, u) } }
                        toast(r.fold({ "Restored ${it.files} save files" + if (it.skipped > 0) " (${it.skipped} skipped)" else "" },
                            { "Restore failed: ${it.message}" }))
                    }
                }) { Text("Restore", color = GtColors.Yellow, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton({ restoreUri = null }) { Text("Cancel", color = GtColors.Cream) } },
        )
    }
    if (confirmResetLayouts) {
        AlertDialog(
            onDismissRequest = { confirmResetLayouts = false },
            containerColor = GtColors.Panel, titleContentColor = GtColors.Cream, textContentColor = GtColors.TextSub,
            title = { Text("Reset layouts?") },
            text = { Text("Every system goes back to the default button layout. Export your layouts first if you want to keep them.") },
            confirmButton = { TextButton({ layouts.resetAll(); confirmResetLayouts = false; toast("Layouts reset") }) {
                Text("Reset", color = GtColors.WarnFg, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ confirmResetLayouts = false }) { Text("Cancel", color = GtColors.Cream) } },
        )
    }
    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            containerColor = GtColors.Panel, titleContentColor = GtColors.Cream, textContentColor = GtColors.Cream,
            title = { Text("Open source licenses") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { Text(LICENSES, fontSize = 13.sp, lineHeight = 19.sp) } },
            confirmButton = { TextButton({ showLicenses = false }) { Text("Close", color = GtColors.Yellow, fontWeight = FontWeight.Bold) } },
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 28.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, fontSize = 14.sp, color = GtColors.TextSub, modifier = Modifier.weight(1f))
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(R8).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = GtColors.Gold, modifier = Modifier.weight(1f))
        GlyphIcon(Glyph.Link, GtColors.Gold, 18.dp)
    }
}

private val LICENSES = """
LibretroDroid 0.14.0 — GPL-3.0
github.com/Swordfish90/LibretroDroid

mGBA (GBA) — MPL-2.0
github.com/libretro/mgba

Snes9x (SNES) — Snes9x license, non-commercial use only
github.com/libretro/snes9x

FCEUmm (NES) — GPL-2.0-or-later
github.com/libretro/libretro-fceumm

Gambatte (GB, GBC) — GPL-2.0
github.com/libretro/gambatte-libretro

Beetle WonderSwan (WS, WSC) — GPL-2.0-or-later
github.com/libretro/beetle-wswan-libretro

Jetpack Compose, AndroidX — Apache-2.0

Inter, Press Start 2P fonts — SIL Open Font License 1.1
""".trimIndent()
