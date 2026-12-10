package us.gametranslate.player.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import us.gametranslate.player.emu.GameLibrary
import us.gametranslate.player.emu.GameSystem
import us.gametranslate.player.emu.InstalledGame
import us.gametranslate.player.emu.PickedFile
import us.gametranslate.player.patch.CheckedRom
import us.gametranslate.player.patch.PatchException
import us.gametranslate.player.patch.PatchInfo
import us.gametranslate.player.patch.Patcher
import us.gametranslate.player.patch.RomCheck
import us.gametranslate.player.patch.RomMatch
import us.gametranslate.player.patch.crcHex

/** Where a translation comes from: a local file (offline test) or the site catalog. */
interface PatchSource {
    val installId: String
    val title: String
    val version: String
    val expectedCrc: Long?
    val expectedSize: Long?
    /** File name of the original ROM, when known. */
    val romName: String
    /** Patch bytes; may download (called on a background thread). */
    fun bytes(): ByteArray
    /** Extra fields kept in game.json (catalog id, target CRC…). */
    val extra: Map<String, Any> get() = emptyMap()
}

/** A patch picked from local storage (milestone 3). */
class LocalPatch(val fileName: String, private val data: ByteArray, val info: PatchInfo) : PatchSource {
    override val title: String
    override val version: String
    override val installId get() = GameLibrary.slug(title)
    override val expectedCrc get() = info.sourceCrc
    override val expectedSize get() = info.sourceSize
    override val romName get() = ""
    override fun bytes() = data
    init {
        val base = fileName.substringBeforeLast('.').replace('_', ' ')
        version = Regex("v\\d+(\\.\\d+)*", RegexOption.IGNORE_CASE).find(base)?.value ?: ""
        title = base.replace(version, "").replace(Regex("\\b(EN|ENG|English)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ").trim().ifEmpty { "Translated game" }
    }
}

internal sealed interface Step {
    data object Pick : Step
    data object Working : Step
    data class Right(val game: InstalledGame, val rom: CheckedRom, val verified: Boolean) : Step
    data class Wrong(val rom: CheckedRom, val needCrc: Long?, val needSize: Long?) : Step
    data class Failed(val message: String) : Step
}

@Composable
fun PatchFlow(onBack: () -> Unit, onPlay: (InstalledGame) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var patch by remember { mutableStateOf<LocalPatch?>(null) }
    var patchError by remember { mutableStateOf<String?>(null) }
    var step by remember { mutableStateOf<Step>(Step.Pick) }

    val pickPatch = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val f = PickedFile.read(context, uri) { it.lowercase().substringAfterLast('.') in setOf("bps", "ups", "ips") }
                        ?: throw PatchException("Pick a .bps, .ups or .ips file")
                    LocalPatch(f.name, f.bytes, Patcher.info(f.bytes))
                }
            }
            r.onSuccess { patch = it; patchError = null }.onFailure { patchError = it.message ?: "Could not read the patch" }
        }
    }
    val pickRom = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val p = patch
        if (uri == null || p == null) return@rememberLauncherForActivityResult
        step = Step.Working
        scope.launch { step = withContext(Dispatchers.IO) { checkAndInstall(context, uri, p) } }
    }

    BackHandler { if (step is Step.Pick || step is Step.Working) onBack() else step = Step.Pick }

    Page {
        BackLink(patch?.title ?: "Settings") { if (step is Step.Pick) onBack() else step = Step.Pick }
        when (val s = step) {
            Step.Pick -> PickStep(patch, patchError, onPickPatch = { pickPatch.launch(arrayOf("*/*")) },
                onPickRom = { pickRom.launch(arrayOf("*/*")) })
            Step.Working -> WorkingCard()
            is Step.Right -> RightRom(s) { onPlay(s.game) }
            is Step.Wrong -> WrongRom(s, patch) { pickRom.launch(arrayOf("*/*")) }
            is Step.Failed -> FailedCard(s.message)
        }
    }
}

@Composable
internal fun WorkingCard(text: String = "Checking your ROM and adding the translation…") = HeroCard {
    PixelHeading("CHECKING", 16, GtColors.Cream)
    Spacer(Modifier.height(12.dp))
    Text(text, fontSize = 15.sp, textAlign = TextAlign.Center)
}

@Composable
internal fun FailedCard(message: String, onRetry: (() -> Unit)? = null) {
    HeroCard {
        StatusIcon(ok = false)
        Spacer(Modifier.height(12.dp))
        PixelHeading("PATCH FAILED", 16, GtColors.Cream)
        Spacer(Modifier.height(12.dp))
        Text(message, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 22.sp)
    }
    if (onRetry != null) PrimaryButton("Pick a file again", onClick = onRetry)
}

/** Reads the picked ROM, checks it against [patch], and installs the translated game. Blocking: call off the main thread. */
internal fun checkAndInstall(context: Context, uri: Uri, patch: PatchSource): Step = try {
    val picked = PickedFile.read(context, uri) { GameSystem.fromFileName(it) != null }
        ?: throw PatchException("Pick a game file (.sfc, .smc, .gba, .gb, .gbc, .nes, .ws, .wsc or .zip)")
    val system = GameSystem.fromFileName(picked.name)!!
    val rom = CheckedRom.of(picked.name, picked.bytes, isSnes = system == GameSystem.SNES)
    when (val m = RomCheck.match(rom, patch.expectedCrc, patch.expectedSize)) {
        is RomMatch.Mismatch -> Step.Wrong(rom, m.expectedCrc, m.expectedSize)
        else -> {
            val bytes = patch.bytes()
            val info = Patcher.info(bytes)
            val game = GameLibrary(context).install(patch.installId, patch.title, patch.version, system, rom, bytes, info, patch.extra)
            Step.Right(game, rom, verified = m == RomMatch.Match)
        }
    }
} catch (e: PatchException) {
    Step.Failed(e.message ?: "Patching failed")
} catch (e: java.io.IOException) {
    Step.Failed("Could not download the translation: ${e.message ?: "no connection"}")
} catch (e: Exception) {
    Step.Failed("Could not read the file: ${e.message ?: e.javaClass.simpleName}")
}

@Composable
private fun PickStep(patch: LocalPatch?, error: String?, onPickPatch: () -> Unit, onPickRom: () -> Unit) {
    HeroCard {
        PixelHeading("PATCH A GAME", 16, GtColors.Cream)
        Spacer(Modifier.height(12.dp))
        Text("Offline test: pick a translation patch, then your own ROM. The app checks the ROM and adds the translation.",
            fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 22.sp)
    }
    PixelHeading("1. TRANSLATION PATCH")
    if (patch != null) {
        MonoBox(
            "${patch.fileName}\n${patch.info.format}" +
                (patch.info.sourceCrc?.let { " · needs CRC32 ${it.crcHex()}" } ?: " · no ROM checksum in IPS")
        )
    }
    error?.let { Text(it, color = GtColors.WarnFg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
    SecondaryButton(if (patch == null) "Pick patch file" else "Pick another patch", onClick = onPickPatch)
    PixelHeading("2. YOUR ROM")
    PrimaryButton("Add your ROM", icon = Glyph.Plus, enabled = patch != null, onClick = onPickRom)
    FootNote("Your ROM stays on your phone. Nothing is uploaded.")
}

@Composable
private fun StatusIcon(ok: Boolean) {
    val fg = if (ok) GtColors.OkFg else GtColors.WarnFg
    Box(
        Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)).background(if (ok) GtColors.OkBg else GtColors.WarnBg)
            .border(3.dp, fg, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(30.dp)) {
            val w = 4.dp.toPx()
            if (ok) {
                drawLine(fg, Offset(size.width * 0.12f, size.height * 0.52f), Offset(size.width * 0.4f, size.height * 0.8f), w, StrokeCap.Round)
                drawLine(fg, Offset(size.width * 0.4f, size.height * 0.8f), Offset(size.width * 0.9f, size.height * 0.2f), w, StrokeCap.Round)
            } else {
                drawLine(fg, Offset(size.width * 0.5f, size.height * 0.12f), Offset(size.width * 0.5f, size.height * 0.62f), w, StrokeCap.Round)
                drawCircle(fg, w * 0.7f, Offset(size.width * 0.5f, size.height * 0.88f))
            }
        }
    }
}

@Composable
internal fun RightRom(s: Step.Right, onPlay: () -> Unit) {
    HeroCard {
        StatusIcon(ok = true)
        Spacer(Modifier.height(12.dp))
        PixelHeading(if (s.verified) "RIGHT ROM" else "ROM ADDED", 16, GtColors.Cream)
        Spacer(Modifier.height(12.dp))
        Text(
            if (s.verified) "This is the exact version the translation was made for."
            else "IPS patches cannot check the ROM version. If the game looks wrong, try another dump.",
            fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 22.sp,
        )
        Spacer(Modifier.height(12.dp))
        MonoBox("${s.rom.name}\nCRC32 ${s.rom.crc.crcHex()}")
    }
    PixelHeading("DONE")
    val steps = buildList {
        add(if (s.verified) "ROM checked" else "ROM read")
        if (s.rom.headerRemoved) add("Copier header removed")
        add("Translation patch ${s.game.version} added".replace("  ", " "))
        add("Added to My games")
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { steps.forEach { DoneRow(it) } }
    Spacer(Modifier.height(8.dp))
    PrimaryButton("Play now", icon = Glyph.Play, onClick = onPlay)
    FootNote("Your original file is not changed. The translated game is kept inside the app.")
}

@Composable
private fun DoneRow(text: String) {
    val sh = RoundedCornerShape(8.dp)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(sh).background(GtColors.Panel).border(2.dp, GtColors.GoldDim, sh)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(Modifier.size(18.dp)) {
            val w = 3.dp.toPx(); val c = GtColors.OkFg
            drawLine(c, Offset(size.width * 0.12f, size.height * 0.52f), Offset(size.width * 0.4f, size.height * 0.8f), w, StrokeCap.Round)
            drawLine(c, Offset(size.width * 0.4f, size.height * 0.8f), Offset(size.width * 0.9f, size.height * 0.2f), w, StrokeCap.Round)
        }
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = GtColors.Cream)
    }
}

@Composable
internal fun WrongRom(s: Step.Wrong, patch: PatchSource?, onPickAnother: () -> Unit) {
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    HeroCard {
        StatusIcon(ok = false)
        Spacer(Modifier.height(12.dp))
        PixelHeading("NOT THIS ROM", 16, GtColors.Cream)
        Spacer(Modifier.height(12.dp))
        Text("This file is a different version. The translation would not work with it.",
            fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 22.sp)
    }
    Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CompareBox("YOUR FILE", GtColors.WarnFg, GtColors.WarnFg, s.rom.name,
            "CRC32 ${s.rom.crc.crcHex()}\n${s.rom.size} bytes", Modifier.weight(1f))
        CompareBox("NEEDED", GtColors.OkFg, GtColors.OkFg, patch?.romName?.ifEmpty { null } ?: patch?.title ?: "Original ROM",
            "CRC32 ${s.needCrc?.crcHex() ?: "?"}\n${s.needSize ?: "?"} bytes", Modifier.weight(1f))
    }
    PixelHeading("USUAL REASONS")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("A revision (Rev 1) or another region.", "The file was already patched by someone else.", "A bad or incomplete dump.")
            .forEach { Text("•  $it", fontSize = 14.sp, lineHeight = 20.sp, color = GtColors.Cream) }
    }
    Spacer(Modifier.height(8.dp))
    PrimaryButton("Pick another file", onClick = onPickAnother)
    Text(
        "Ask on the forum", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = GtColors.Gold,
        textDecoration = TextDecoration.Underline, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().height(44.dp).clickable { uri.openUri("https://gametranslate.us/community/") }.padding(top = 12.dp),
    )
}

@Composable
private fun CompareBox(title: String, border: Color, titleColor: Color, name: String, detail: String, modifier: Modifier) {
    val sh = RoundedCornerShape(8.dp)
    Column(
        modifier.fillMaxHeight().clip(sh).background(GtColors.Panel).border(2.dp, border, sh).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = titleColor)
        Text(name, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp, color = GtColors.Cream)
        Text(detail, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp, color = GtColors.Cream)
    }
}
