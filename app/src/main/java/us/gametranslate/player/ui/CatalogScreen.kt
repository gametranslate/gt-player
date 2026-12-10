package us.gametranslate.player.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import us.gametranslate.player.catalog.CatalogGame
import us.gametranslate.player.catalog.CatalogRepository
import us.gametranslate.player.emu.GameSystem
import us.gametranslate.player.emu.InstalledGame

/** A catalog entry as a patch source: the patch is downloaded only after the ROM matched. */
class CatalogPatch(private val repo: CatalogRepository, val game: CatalogGame) : PatchSource {
    override val installId get() = "gt-${game.id}"
    override val title get() = game.name
    override val version get() = game.version
    override val expectedCrc get() = game.romCrc.toLongOrNull(16)
    override val expectedSize get() = game.romSize.takeIf { it > 0 }
    override val romName get() = game.romName
    override fun bytes() = repo.patchBytes(game)
    override val extra: Map<String, Any>
        get() = mapOf("catalogId" to game.id, "patchSha256" to game.patchSha256, "link" to game.link, "thumb" to game.thumb)
}

/** Filter chips: GB covers GB and GBC, WS covers WS and WSC. */
private enum class Filter(val label: String, val systems: Set<GameSystem>?) {
    All("All", null), GBA("GBA", setOf(GameSystem.GBA)), SNES("SNES", setOf(GameSystem.SNES)),
    NES("NES", setOf(GameSystem.NES)), GB("GB", setOf(GameSystem.GB, GameSystem.GBC)), WS("WS", setOf(GameSystem.WS, GameSystem.WSC)),
}

@Composable
fun LibraryTab(model: AppModel, onOpen: (CatalogGame) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(Filter.All) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Search translations", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = GtColors.TextSub)
        SearchField(query) { query = it }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Filter.entries.forEach { f ->
            val on = f == filter
            Box(
                Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(6.dp))
                    .background(if (on) GtColors.Yellow else GtColors.Panel)
                    .border(2.dp, if (on) GtColors.OnYellow else GtColors.GoldDim, RoundedCornerShape(6.dp))
                    .clickable { filter = f },
                contentAlignment = Alignment.Center,
            ) { Text(f.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (on) GtColors.OnYellow else GtColors.Cream) }
        }
    }
    model.offline?.let { Text(it, fontSize = 13.sp, color = GtColors.WarnFg, lineHeight = 18.sp) }

    val q = query.trim().lowercase()
    val games = model.catalog
        .filter { filter.systems == null || it.system in filter.systems!! }
        .filter { q.isEmpty() || it.name.lowercase().contains(q) || it.title.lowercase().contains(q) }
        .sortedByDescending { it.date }

    PixelHeading("NEW PATCHES", modifier = Modifier.padding(top = 4.dp))
    when {
        model.catalog.isEmpty() && model.loading -> Text("Loading translations…", fontSize = 14.sp, color = GtColors.TextSub)
        model.catalog.isEmpty() -> EmptyNote("No translations yet", "Pull the list again when you are online.")
        games.isEmpty() -> Text("No translation matches.", fontSize = 14.sp, color = GtColors.TextSub)
        else -> games.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { g -> GameCard(g, model, Modifier.weight(1f).fillMaxHeight()) { onOpen(g) } }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    FootNote("No ROMs inside. You add your own copy.")
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    BasicTextField(
        value, onChange, singleLine = true,
        textStyle = TextStyle(color = GtColors.Cream, fontSize = 15.sp, fontFamily = GtFonts.Inter),
        cursorBrush = SolidColor(GtColors.Yellow),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().height(46.dp).clip(R8).background(GtColors.Panel2).border(2.dp, GtColors.GoldDim, R8)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GlyphIcon(Glyph.Search, GtColors.TextSub, 18.dp)
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text("Game name", fontSize = 15.sp, color = GtColors.TextSub)
                    inner()
                }
            }
        },
    )
}

@Composable
private fun GameCard(g: CatalogGame, model: AppModel, modifier: Modifier, onClick: () -> Unit) {
    val mine = model.installedFor(g)
    Column(
        modifier.padding(bottom = 3.dp).hardShadow(3.dp, 10.dp).clip(R10).background(GtColors.Panel)
            .border(2.dp, GtColors.Gold, R10).clickable(onClick = onClick).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GameArt(g.thumb, g.system, 88.dp)
        Text(g.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp, maxLines = 2,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.height(36.dp))
        Spacer(Modifier.weight(1f))
        when {
            mine == null -> StatusChip("Add your ROM", ok = false)
            model.updateFor(mine) != null -> StatusChip("Update ${g.version}".trim(), ok = false)
            else -> StatusChip("Ready to play", ok = true)
        }
    }
}

/** One translation: what ROM is needed, then the check → patch → play flow. */
@Composable
fun GamePage(model: AppModel, game: CatalogGame, onBack: () -> Unit, onPlay: (InstalledGame) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    val source = remember(game) { CatalogPatch(model.repo, game) }
    var step by remember { mutableStateOf<Step>(Step.Pick) }
    var confirmRemove by remember { mutableStateOf(false) }
    var updateError by remember { mutableStateOf<String?>(null) }
    val mine = model.installedFor(game)
    val update = mine?.let { model.updateFor(it) }

    val pickRom = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        u ?: return@rememberLauncherForActivityResult
        step = Step.Working
        scope.launch {
            step = withContext(Dispatchers.IO) { checkAndInstall(context, u, source) }
            model.reloadInstalled()
        }
    }
    BackHandler { if (step is Step.Pick || step is Step.Working) onBack() else step = Step.Pick }

    Page {
        BackLink(if (step is Step.Pick) "Library" else game.name) { if (step is Step.Pick) onBack() else step = Step.Pick }
        when (val s = step) {
            Step.Pick -> {
                GameArt(game.thumb, game.system, 150.dp, frame = true, tagBig = true)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(game.name, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold)
                    Text("English patch ${game.version} · ${game.patchFormat.uppercase()}".replace("  ", " "), fontSize = 14.sp, color = GtColors.TextSub)
                }
                when {
                    mine != null && update != null -> {
                        Section(fill = GtColors.Panel2) {
                            Text("Patch ${update.version} is out", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                            Text("Your in-game saves carry over. Save states from ${mine.version.ifEmpty { "the old version" }} may not load.",
                                fontSize = 13.sp, lineHeight = 19.sp, color = GtColors.TextSub)
                        }
                        val busy = mine.id in model.updating
                        PrimaryButton(if (busy) "Updating…" else "Update to ${update.version}".trim(), icon = Glyph.Download, enabled = !busy) {
                            scope.launch { updateError = model.applyUpdate(mine, update) }
                        }
                        updateError?.let { Text(it, fontSize = 13.sp, color = GtColors.WarnFg, lineHeight = 18.sp) }
                        SecondaryButton("Play ${mine.version}".trim(), icon = Glyph.Play) { onPlay(mine) }
                    }
                    mine != null -> {
                        Section {
                            PixelHeading("IN MY GAMES")
                            Text("Patch ${mine.version} is added. Your saves are kept on this phone.".replace("  ", " "),
                                fontSize = 14.sp, lineHeight = 20.sp)
                        }
                        PrimaryButton("Play", icon = Glyph.Play) { onPlay(mine) }
                    }
                    else -> {
                        Section {
                            PixelHeading("WHAT YOU NEED")
                            Text("Your own copy of the original game:", fontSize = 14.sp, lineHeight = 20.sp)
                            MonoBox(
                                game.romName.ifEmpty { "Original ${game.system.label} ROM" } +
                                    "\nCRC32 " + game.romCrc.ifEmpty { "not given" } +
                                    (if (game.romSize > 0) "\n${game.romSize} bytes" else "")
                            )
                        }
                        PrimaryButton("Add your ROM", icon = Glyph.Plus) { pickRom.launch(arrayOf("*/*")) }
                        PixelHeading("HOW IT WORKS", modifier = Modifier.padding(top = 4.dp))
                        listOf("Pick the ROM file on your phone.", "The app checks it is the right version.",
                            "It adds the translation and starts the game.").forEachIndexed { i, t -> NumberedStep(i + 1, t) }
                    }
                }
                if (game.link.isNotEmpty()) {
                    Row(
                        Modifier.height(44.dp).clip(R8).clickable { runCatching { uri.openUri(game.link) } },
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GlyphIcon(Glyph.Link, GtColors.Gold, 18.dp)
                        Text("Read the translation post", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = GtColors.Gold,
                            textDecoration = TextDecoration.Underline)
                    }
                }
                if (mine != null) {
                    Text("Remove from My games", fontSize = 13.sp, color = GtColors.TextSub, textDecoration = TextDecoration.Underline,
                        modifier = Modifier.height(40.dp).clip(R8).clickable { confirmRemove = true }.padding(top = 10.dp))
                }
                FootNote("Your ROM stays on your phone. Nothing is uploaded.")
            }
            Step.Working -> WorkingCard("Checking your ROM, downloading the translation and patching…")
            is Step.Right -> RightRom(s) { onPlay(s.game) }
            is Step.Wrong -> WrongRom(s, source) { pickRom.launch(arrayOf("*/*")) }
            is Step.Failed -> FailedCard(s.message) { pickRom.launch(arrayOf("*/*")) }
        }
    }

    if (confirmRemove && mine != null) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            containerColor = GtColors.Panel, titleContentColor = GtColors.Cream, textContentColor = GtColors.TextSub,
            title = { Text("Remove ${mine.title}?") },
            text = { Text("The translated game and its saves are deleted from this phone. Back up your saves in Settings first if you want to keep them.") },
            confirmButton = { TextButton({ model.remove(mine); confirmRemove = false }) { Text("Remove", color = GtColors.WarnFg, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ confirmRemove = false }) { Text("Cancel", color = GtColors.Cream) } },
        )
    }
}

@Composable
private fun NumberedStep(n: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).background(GtColors.Panel2).border(2.dp, GtColors.Gold, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) { Text("$n", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = GtColors.Gold) }
        Text(text, fontSize = 14.sp, lineHeight = 20.sp)
    }
}
