package us.gametranslate.player.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import us.gametranslate.player.emu.InstalledGame

enum class Tab(val label: String) { Library("Library"), MyGames("My games"), Settings("Settings") }

/**
 * The whole app outside the player. Header and tabs scroll with the page (no sticky bars).
 * Full-screen pages (a game, the offline patch tool) replace the tabs until Back.
 */
@Composable
fun AppShell(model: AppModel, onPlay: (InstalledGame) -> Unit) {
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(Tab.Library) }
    var gameId by rememberSaveable { mutableStateOf<Int?>(null) }
    var offlinePatch by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { model.refresh() }

    GtBackground {
        val open = gameId?.let { id -> model.catalog.firstOrNull { it.id == id } }
        when {
            open != null -> GamePage(model, open, onBack = { gameId = null }, onPlay = onPlay)
            offlinePatch -> PatchFlow(onBack = { offlinePatch = false; model.reloadInstalled() }, onPlay = onPlay)
            else -> {
                if (tab != Tab.Library) BackHandler { tab = Tab.Library }
                Page {
                    Header(showRefresh = tab == Tab.Library, refreshing = model.loading) { scope.launch { model.refresh() } }
                    Tabs(tab) { tab = it }
                    when (tab) {
                        Tab.Library -> LibraryTab(model) { gameId = it.id }
                        Tab.MyGames -> MyGamesTab(model, onPlay, onOpenGame = { gameId = it }, onLibrary = { tab = Tab.Library })
                        Tab.Settings -> SettingsTab(model, onOfflinePatch = { offlinePatch = true })
                    }
                }
            }
        }
    }
}

/** Scrolling page body with the standard 16dp margins and 14dp gaps. */
@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
private fun Header(showRefresh: Boolean, refreshing: Boolean, onRefresh: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Logo()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PixelHeading("GT PLAYER", 14, GtColors.Cream)
            Text("by Game Translate", fontSize = 12.sp, color = GtColors.TextSub)
        }
        if (showRefresh) IconTile(Glyph.Refresh, if (refreshing) "Checking for new patches" else "Check for new patches", onClick = onRefresh)
    }
}

/** The app icon, framed in gold. */
@Composable
private fun Logo() {
    androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(us.gametranslate.player.R.drawable.gt_logo), contentDescription = null,
        modifier = Modifier.size(44.dp).clip(R8).border(2.dp, GtColors.Gold, R8),
    )
}

@Composable
private fun Tabs(current: Tab, onPick: (Tab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(R10).background(GtColors.Panel).border(2.dp, GtColors.Gold, R10).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Tab.entries.forEach { t ->
            val on = t == current
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(6.dp))
                    .background(if (on) GtColors.Yellow else GtColors.Panel)
                    .clickable { onPick(t) },
                contentAlignment = Alignment.Center,
            ) {
                Text(t.label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (on) GtColors.OnYellow else GtColors.Cream)
            }
        }
    }
}

/** Message shown in place of an empty list. */
@Composable
internal fun EmptyNote(title: String, text: String, action: String? = null, onAction: () -> Unit = {}) {
    Section {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = GtColors.TextSub)
        if (action != null) { Spacer(Modifier.heightIn(min = 4.dp)); SecondaryButton(action, onClick = onAction) }
    }
}
