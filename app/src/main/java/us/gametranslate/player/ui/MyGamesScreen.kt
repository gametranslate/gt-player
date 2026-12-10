package us.gametranslate.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import us.gametranslate.player.emu.InstalledGame

@Composable
fun MyGamesTab(model: AppModel, onPlay: (InstalledGame) -> Unit, onOpenGame: (Int) -> Unit, onLibrary: () -> Unit) {
    val scope = rememberCoroutineScope()
    val errors = remember { mutableStateMapOf<String, String>() }
    var confirm by remember { mutableStateOf<InstalledGame?>(null) }

    model.installed.forEach { g ->
        val up = model.updateFor(g) ?: return@forEach
        val busy = g.id in model.updating
        Section(fill = GtColors.Panel2) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlyphIcon(Glyph.Download, GtColors.Gold, 20.dp)
                Text("${up.name}: patch ${up.version} is out", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 20.sp)
            }
            Text("Your in-game saves carry over. Save states from ${g.version.ifEmpty { "the old version" }} may not load.",
                fontSize = 13.sp, lineHeight = 19.sp, color = GtColors.TextSub)
            errors[g.id]?.let { Text(it, fontSize = 13.sp, lineHeight = 18.sp, color = GtColors.WarnFg) }
            PrimaryButton(if (busy) "Updating…" else "Update", enabled = !busy, modifier = Modifier.padding(top = 2.dp)) {
                scope.launch { model.applyUpdate(g, up)?.let { errors[g.id] = it } ?: errors.remove(g.id) }
            }
        }
    }

    PixelHeading("READY TO PLAY", modifier = Modifier.padding(top = 4.dp))
    if (model.installed.isEmpty()) {
        EmptyNote("No games yet", "Pick a translation in the Library and add your own ROM. It shows up here, ready to play.",
            action = "Open the Library", onAction = onLibrary)
    }
    model.installed.forEach { g ->
        Row(
            Modifier.fillMaxWidth().padding(bottom = 3.dp).hardShadow(3.dp, 10.dp).clip(R10).background(GtColors.Panel)
                .border(2.dp, GtColors.Gold, R10)
                .clickable { g.catalogId?.takeIf { id -> model.catalog.any { it.id == id } }?.let(onOpenGame) ?: onPlay(g) }
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(64.dp)) { GameArt(g.thumb.ifEmpty { null }, null, 64.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(g.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(g.system.label + " · " + (if (g.catalogId == null) "own patch" else "patch") + g.version.takeIf { it.isNotEmpty() }?.let { " $it" }.orEmpty(),
                    fontSize = 12.sp, color = GtColors.TextSub)
            }
            // Catalog games are removed from their game page; games patched from a file only live here.
            if (g.catalogId == null) IconTile(Glyph.Trash, "Remove ${g.title}") { confirm = g }
            IconTile(Glyph.Play, "Play ${g.title}", filled = true) { onPlay(g) }
        }
    }
    FootNote("Saves stay on this phone. Back them up in Settings.")

    confirm?.let { g ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = GtColors.Panel, titleContentColor = GtColors.Cream, textContentColor = GtColors.TextSub,
            title = { Text("Remove ${g.title}?") },
            text = { Text("The translated game and its saves are deleted from this phone. Back up your saves in Settings first if you want to keep them.") },
            confirmButton = { TextButton({ model.remove(g); confirm = null }) { Text("Remove", color = GtColors.WarnFg, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton({ confirm = null }) { Text("Cancel", color = GtColors.Cream) } },
        )
    }
}
