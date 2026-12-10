package us.gametranslate.player.play

import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.window.DialogProperties
import com.swordfish.libretrodroid.GLRetroView
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import us.gametranslate.player.emu.GameSystem
import us.gametranslate.player.emu.AppSettings
import us.gametranslate.player.ui.Glyph
import us.gametranslate.player.ui.GlyphIcon
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min

// Layout follows mockup/source/Play.dc.html: 844x390 design, 216-unit side panels, game centred.
// Each control sits in its side panel at a Placement the player can change in the layout editor.
private const val GAME_MARGIN = 15f
private const val MIN_UNIT = 0.85f

private val LocalTheme = staticCompositionLocalOf { ControllerTheme.NightGold }
/** Short buzz on press when the player turned it on in Settings. */
private val LocalBuzz = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
fun PlayerScreen(
    system: GameSystem, retroView: GLRetroView, controller: PlayerController, onQuit: () -> Unit,
    store: LayoutStore, opacity: Float = 1f, haptics: Boolean = true, onFastSpeed: (Int) -> Unit = {},
    onShowFps: (Boolean) -> Unit = {},
) {
    var controlsVisible by remember { mutableStateOf(true) }
    var menuOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var theme by remember { mutableStateOf(ControllerTheme.byId(store.themeId)) }
    val layout = remember { mutableStateMapOf<Control, Placement>().apply { putAll(store.layout(system)) } }
    var selected by remember { mutableStateOf<Control?>(null) }
    val view = LocalView.current
    val buzz: () -> Unit = if (haptics) ({ view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }) else ({})

    CompositionLocalProvider(LocalBuzz provides buzz, LocalTheme provides theme) {
        BoxWithConstraints(Modifier.fillMaxSize().background(theme.background)) {
            val w = maxWidth.value
            val h = maxHeight.value
            // The game keeps its size; controls shrink to fit the side panels instead.
            var unit = min(h / ControllerLayout.PANEL_H, 1.35f)
            var gameH = h - 2 * GAME_MARGIN * unit
            var gameW = gameH * system.aspect
            val side = (w - gameW) / 2
            // Controls may shrink to 85% at most (keeps touch targets near 44dp); past that the game gives way a little.
            if (side < ControllerLayout.PANEL_W * unit) unit = maxOf(side / ControllerLayout.PANEL_W, MIN_UNIT)
            if (gameW > w - 2 * ControllerLayout.PANEL_W * unit) {
                gameW = w - 2 * ControllerLayout.PANEL_W * unit
                gameH = gameW / system.aspect
            }
            val u = unit

            Box(Modifier.align(Alignment.Center).size(gameW.dp, gameH.dp).clip(RoundedCornerShape(4.dp))) {
                AndroidView(factory = { retroView }, modifier = Modifier.fillMaxSize())
                if (controller.showFps) FpsBadge(controller, Modifier.align(Alignment.TopStart).padding(6.dp))
                controller.notice?.takeIf { !editing }?.let { NoticeBar(it, controller::undoLast, Modifier.align(Alignment.BottomCenter)) }
                if (editing) EditBar(
                    selected, layout,
                    onSize = { d -> selected?.let { c -> layout[c] = ControllerLayout.clamp(c, layout[c]!!.let { it.copy(scale = it.scale + d) }) } },
                    onReset = { layout.clear(); layout.putAll(ControllerLayout.defaults); selected = null },
                    onDone = { store.save(system, layout.toMap()); editing = false; selected = null },
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            for (s in Side.entries) {
                Box(
                    Modifier.align(if (s == Side.Left) Alignment.CenterStart else Alignment.CenterEnd)
                        .size((ControllerLayout.PANEL_W * u).dp, (ControllerLayout.PANEL_H * u).dp)
                        .alpha(if (editing) 1f else opacity),
                ) {
                    Control.entries.filter { it.side == s && it.shownFor(system) }.forEach { c ->
                        val always = c == Control.Menu || c == Control.Hide
                        if (!controlsVisible && !always && !editing) return@forEach
                        Placed(c, layout[c]!!, u, editing, selected == c,
                            onSelect = { selected = c },
                            onMove = { dx, dy -> layout[c] = ControllerLayout.clamp(c, layout[c]!!.let { it.copy(x = it.x + dx, y = it.y + dy) }) },
                        ) { uu -> ControlContent(c, uu, system, controller, controlsVisible, onMenu = { menuOpen = true }, onHide = { controlsVisible = !controlsVisible }) }
                    }
                }
            }
        }

        if (menuOpen) PlayerMenu(
            controller, theme,
            onTheme = { theme = it; store.themeId = it.id },
            onSpeed = { controller.changeFastSpeed(it); onFastSpeed(it) },
            onFps = { controller.showFps = it; onShowFps(it) },
            onEdit = { menuOpen = false; controlsVisible = true; editing = true },
            onDismiss = { menuOpen = false }, onQuit = onQuit,
        )
    }
}

/** A control at its placement. In edit mode a frame on top takes the touches: drag to move, tap to select. */
@Composable
private fun BoxScope.Placed(
    c: Control, p: Placement, u: Float, editing: Boolean, isSelected: Boolean,
    onSelect: () -> Unit, onMove: (Float, Float) -> Unit, content: @Composable (Float) -> Unit,
) {
    val uu = u * p.scale
    Box(Modifier.offset((p.x * u).dp, (p.y * u).dp).size((c.w * uu).dp, (c.h * uu).dp)) {
        content(uu)
        if (editing) {
            val t = LocalTheme.current
            val color = if (isSelected) t.tool else t.text.copy(alpha = 0.7f)
            Box(
                Modifier.matchParentSize()
                    .drawWithContent {
                        drawRoundRect(color.copy(alpha = if (isSelected) 0.22f else 0.08f), cornerRadius = CornerRadius(6.dp.toPx()))
                        drawRoundRect(color, cornerRadius = CornerRadius(6.dp.toPx()), style = Stroke(2.dp.toPx(),
                            pathEffect = if (isSelected) null else PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))))
                    }
                    .semantics { contentDescription = "Move ${c.label}" }
                    .pointerInput(c) {
                        detectDragGestures(onDragStart = { onSelect() }) { change, drag ->
                            change.consume()
                            onMove(drag.x / density / u, drag.y / density / u)
                        }
                    }
                    .clickable(onClick = onSelect),
            )
        }
    }
}

@Composable
private fun ControlContent(
    c: Control, u: Float, system: GameSystem, controller: PlayerController, visible: Boolean,
    onMenu: () -> Unit, onHide: () -> Unit,
) {
    when (c) {
        Control.Menu -> ToolIcon(u, "Menu", onMenu) { MenuGlyph() }
        Control.Hide -> ToolIcon(u, if (visible) "Hide on-screen controls" else "Show on-screen controls", onHide) { EyeGlyph(crossed = visible) }
        Control.L -> Bumper("L", u, left = true) { controller.key(KeyEvent.KEYCODE_BUTTON_L1, it) }
        Control.R -> Bumper("R", u, left = false) { controller.key(KeyEvent.KEYCODE_BUTTON_R1, it) }
        Control.DPad -> DPad(u, controller::dpad)
        Control.Select -> Pill("Select", u) { controller.key(KeyEvent.KEYCODE_BUTTON_SELECT, it) }
        Control.Start -> Pill("Start", u) { controller.key(KeyEvent.KEYCODE_BUTTON_START, it) }
        Control.Face -> FaceButtons(u, system.hasXY, controller::key)
        Control.Save -> Tool("Save", Glyph.Save, 88f, u, onClick = { controller.save() })
        Control.Load -> HoldTool("Load", Glyph.Load, 88f, u, onHeld = { controller.load() })
        Control.Fast -> Tool(if (controller.fastForward) "Fast ×${controller.fastSpeed} on" else "Fast forward ×${controller.fastSpeed}", Glyph.Fast, 184f, u,
            active = controller.fastForward, onClick = { controller.toggleFastForward() })
    }
}

private fun Modifier.at(x: Float, y: Float, u: Float) = offset((x * u).dp, (y * u).dp)
private fun Float.du(u: Float): Dp = (this * u).dp

/** Reports finger down / all fingers up; works with several buttons held at once. */
private fun Modifier.holdInput(onChange: (Boolean) -> Unit) = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        onChange(true)
        do {
            val event = awaitPointerEvent()
        } while (event.changes.any { it.pressed })
        onChange(false)
    }
}

@Composable
private fun GameButton(
    label: String, x: Float, y: Float, w: Float, h: Float, u: Float, shape: Shape,
    fill: Color? = null, pressedFill: Color? = null, border: Color? = null, textColor: Color? = null,
    fontSize: Float = 15f, onChange: (Boolean) -> Unit,
) {
    val t = LocalTheme.current
    var pressed by remember { mutableStateOf(false) }
    val buzz = LocalBuzz.current
    Box(
        Modifier
            .at(x, y, u)
            .size(w.du(u), h.du(u))
            .clip(shape)
            .background(if (pressed) pressedFill ?: t.fillPressed else fill ?: t.fill)
            .border((2f * u).coerceAtLeast(1f).dp, border ?: t.border, shape)
            .semantics { contentDescription = label }
            .holdInput { pressed = it; if (it) buzz(); onChange(it) },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = textColor ?: t.text, fontWeight = FontWeight.ExtraBold, fontSize = (fontSize * u).sp)
    }
}

@Composable
private fun Bumper(label: String, u: Float, left: Boolean, onChange: (Boolean) -> Unit) {
    val big = 22f * u; val small = 8f * u
    val shape = if (left) RoundedCornerShape(big.dp, small.dp, small.dp, small.dp)
    else RoundedCornerShape(small.dp, big.dp, small.dp, small.dp)
    GameButton(label, 0f, 0f, 128f, 44f, u, shape, onChange = onChange)
}

@Composable
private fun Pill(label: String, u: Float, onChange: (Boolean) -> Unit) =
    GameButton(label, 0f, 0f, 96f, 44f, u, RoundedCornerShape(50), fill = Color.Transparent, fontSize = 13f, onChange = onChange)

@Composable
private fun FaceButtons(u: Float, hasXY: Boolean, key: (Int, Boolean) -> Unit) {
    val t = LocalTheme.current
    Box(Modifier.size(156f.du(u))) {
        @Composable fun button(label: String, code: Int, px: Float, py: Float) {
            val colors = t.face[label]
            GameButton(label, px, py, 52f, 52f, u, CircleShape, fill = colors?.first,
                pressedFill = colors?.first?.copy(alpha = 0.7f), border = colors?.first ?: t.border, textColor = colors?.second,
                fontSize = 16f) { key(code, it) }
        }
        if (hasXY) {
            button("X", KeyEvent.KEYCODE_BUTTON_X, 52f, 0f)
            button("Y", KeyEvent.KEYCODE_BUTTON_Y, 0f, 52f)
            button("A", KeyEvent.KEYCODE_BUTTON_A, 104f, 52f)
            button("B", KeyEvent.KEYCODE_BUTTON_B, 52f, 104f)
        } else {
            // Two-button systems: B low-left, A high-right, same size and diagonal as the 4-button layout.
            button("B", KeyEvent.KEYCODE_BUTTON_B, 18f, 70f)
            button("A", KeyEvent.KEYCODE_BUTTON_A, 86f, 34f)
        }
    }
}

/** 8-way d-pad: one touch area, direction follows the finger (slide between directions without lifting). */
@Composable
private fun DPad(u: Float, onDir: (Float, Float) -> Unit) {
    val t = LocalTheme.current
    var dir by remember { mutableStateOf(0 to 0) }
    val buzz = LocalBuzz.current
    Box(
        Modifier
            .size(140f.du(u))
            .semantics { contentDescription = "D-pad" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun update(p: Offset) {
                        val cx = size.width / 2f; val cy = size.height / 2f
                        val dx = p.x - cx; val dy = p.y - cy
                        val dead = size.width * 0.12f
                        val d = if (abs(dx) < dead && abs(dy) < dead) 0 to 0 else {
                            val sector = ((Math.toDegrees(atan2(dy, dx).toDouble()) + 360 + 22.5) % 360 / 45).toInt()
                            listOf(1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1)[sector]
                        }
                        if (d != dir) { if (d != (0 to 0)) buzz(); dir = d; onDir(d.first.toFloat(), d.second.toFloat()) }
                    }
                    update(awaitFirstDown(requireUnconsumed = false).position)
                    while (true) {
                        val e = awaitPointerEvent()
                        val p = e.changes.firstOrNull { it.pressed } ?: break
                        update(p.position)
                    }
                    dir = 0 to 0; onDir(0f, 0f)
                }
            }
    ) {
        val s = 46f
        val r = RoundedCornerShape((8f * u).dp)
        @Composable fun arm(px: Float, py: Float, on: Boolean) =
            Box(Modifier.at(px, py, u).size(s.du(u)).clip(r).background(if (on) t.fillPressed else t.dpad))
        arm(47f, 0f, dir.second < 0)
        arm(0f, 47f, dir.first < 0)
        Box(Modifier.at(47f, 47f, u).size(s.du(u)).background(t.dpad))
        arm(94f, 47f, dir.first > 0)
        arm(47f, 94f, dir.second > 0)
    }
}

@Composable
private fun ToolIcon(u: Float, label: String, onClick: () -> Unit, glyph: @Composable () -> Unit) {
    val t = LocalTheme.current
    val shape = RoundedCornerShape((8f * u).dp)
    Box(
        Modifier.size(44f.du(u)).clip(shape).border((2f * u).dp, t.border, shape)
            .semantics { contentDescription = label }.clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.size(20f.du(u))) { glyph() } }
}

@Composable
private fun MenuGlyph() {
    val c = LocalTheme.current.text
    Canvas(Modifier.fillMaxSize()) {
        val sw = size.width * 0.12f
        for (f in listOf(0.29f, 0.5f, 0.71f)) {
            drawLine(c, Offset(size.width * 0.17f, size.height * f), Offset(size.width * 0.83f, size.height * f), sw, StrokeCap.Round)
        }
    }
}

@Composable
private fun EyeGlyph(crossed: Boolean) {
    val c = LocalTheme.current.text
    Canvas(Modifier.fillMaxSize()) {
        val sw = size.width * 0.1f
        val p = Path().apply {
            moveTo(size.width * 0.08f, size.height * 0.5f)
            quadraticTo(size.width * 0.5f, size.height * 0.0f, size.width * 0.92f, size.height * 0.5f)
            quadraticTo(size.width * 0.5f, size.height * 1.0f, size.width * 0.08f, size.height * 0.5f)
        }
        drawPath(p, c, style = Stroke(sw))
        drawCircle(c, size.width * 0.1f, center, style = Stroke(sw))
        if (crossed) drawLine(c, Offset(size.width * 0.15f, size.height * 0.85f), Offset(size.width * 0.85f, size.height * 0.15f), sw, StrokeCap.Round)
    }
}

private val ToolShape = RoundedCornerShape(8.dp)

@Composable
private fun Tool(label: String, glyph: Glyph, w: Float, u: Float, active: Boolean = false, onClick: () -> Unit) {
    val t = LocalTheme.current
    Box(
        Modifier.size(w.du(u), 44f.du(u)).clip(ToolShape)
            .background(t.tool.copy(alpha = if (active) 0.35f else 0.12f))
            .border((2f * u).dp, t.tool, ToolShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { ToolLabel(label, glyph, u) }
}

@Composable
private fun ToolLabel(label: String, glyph: Glyph, u: Float) {
    val t = LocalTheme.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((7f * u).dp)) {
        GlyphIcon(glyph, t.toolText, (15f * u).dp)
        Text(label, color = t.toolText, fontWeight = FontWeight.ExtraBold, fontSize = (13f * u).sp, maxLines = 1)
    }
}

/** Must be held ~0.5 s; a ring runs around the button while held. Prevents loading by accident. */
@Composable
private fun HoldTool(label: String, glyph: Glyph, w: Float, u: Float, onHeld: () -> Unit) {
    val t = LocalTheme.current
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    Box(
        Modifier.size(w.du(u), 44f.du(u)).clip(ToolShape)
            .background(t.tool.copy(alpha = 0.12f))
            .border((2f * u).dp, t.tool.copy(alpha = 0.6f), ToolShape)
            .drawWithContent {
                drawContent()
                if (progress.value > 0f) {
                    val inset = 2f * density * u
                    val path = Path().apply {
                        addRoundRect(androidx.compose.ui.geometry.RoundRect(
                            inset, inset, size.width - inset, size.height - inset, CornerRadius(6f * density)))
                    }
                    val measure = PathMeasure().apply { setPath(path, false) }
                    val seg = Path()
                    measure.getSegment(0f, measure.length * progress.value, seg, true)
                    drawPath(seg, t.text, style = Stroke(3f * density * u, cap = StrokeCap.Round))
                }
            }
            .semantics { contentDescription = "$label: hold to load" }
            .holdInput { down ->
                job?.cancel()
                job = scope.launch {
                    if (down) {
                        progress.snapTo(0f)
                        progress.animateTo(1f, tween(500, easing = LinearEasing))
                        onHeld()
                    }
                    progress.snapTo(0f)
                }
            },
        contentAlignment = Alignment.Center,
    ) { ToolLabel(label, glyph, u) }
}

@Composable
private fun NoticeBar(n: PlayerController.Notice, onUndo: () -> Unit, modifier: Modifier) {
    val t = LocalTheme.current
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier
            .padding(bottom = 12.dp)
            .height(40.dp)
            .clip(shape)
            .background(t.panel.copy(alpha = 0.94f))
            .border(1.dp, t.tool.copy(alpha = 0.6f), shape)
            .padding(start = 14.dp, end = if (n.canUndo) 6.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(n.text, color = t.panelText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        if (n.canUndo) SmallButton("Undo", onClick = onUndo)
    }
}

@Composable
private fun SmallButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val t = LocalTheme.current
    Box(
        modifier.height(36.dp).clip(RoundedCornerShape(6.dp)).background(if (enabled) t.tool else t.tool.copy(alpha = 0.3f))
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = t.panel, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold) }
}

/** Layout editor bar, over the game: size of the selected control, reset, done. */
@Composable
private fun EditBar(
    selected: Control?, layout: Map<Control, Placement>, onSize: (Float) -> Unit, onReset: () -> Unit, onDone: () -> Unit,
    modifier: Modifier,
) {
    val t = LocalTheme.current
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier.width(360.dp).clip(shape).background(t.panel.copy(alpha = 0.95f)).border(2.dp, t.tool, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("EDIT LAYOUT", color = t.tool, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        Text(
            selected?.let { "${it.label} · ${(layout[it]!!.scale * 100).toInt()}%" } ?: "Drag a control to move it. Tap one to resize it.",
            color = t.panelText, fontSize = 13.sp,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton("Smaller", Modifier.weight(1f), enabled = selected != null) { onSize(-0.1f) }
            SmallButton("Bigger", Modifier.weight(1f), enabled = selected != null) { onSize(0.1f) }
            SmallButton("Reset", Modifier.weight(1f), onClick = onReset)
            SmallButton("Done", Modifier.weight(1f), onClick = onDone)
        }
    }
}

@Composable
private fun PlayerMenu(
    controller: PlayerController, theme: ControllerTheme, onTheme: (ControllerTheme) -> Unit, onEdit: () -> Unit,
    onSpeed: (Int) -> Unit,
    onFps: (Boolean) -> Unit,
    onDismiss: () -> Unit, onQuit: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val shape = RoundedCornerShape(14.dp)
        Box(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 20.dp), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 640.dp).fillMaxWidth().clip(shape).background(theme.panel).border(3.dp, theme.tool, shape)
                    .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("GAME MENU", color = theme.tool, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, letterSpacing = 1.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    // Left: options
                    Column(Modifier.weight(1.25f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MenuLabel("Save slot", theme)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (s in 1..4) Choice("$s", controller.slot == s, theme, Modifier.weight(1f)) { controller.slot = s }
                        }
                        MenuLabel("Fast forward speed", theme, Modifier.padding(top = 6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppSettings.FAST_SPEEDS.forEach { sp ->
                                Choice("×$sp", controller.fastSpeed == sp, theme, Modifier.weight(1f)) { onSpeed(sp) }
                            }
                        }
                        MenuLabel("Controller theme · ${theme.name}", theme, Modifier.padding(top = 6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ControllerTheme.all.forEach { th ->
                                ThemeSwatch(th, th.id == theme.id, Modifier.weight(1f).height(42.dp)) { onTheme(th) }
                            }
                        }
                    }
                    // Right: actions
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        MenuRow("Resume", theme, primary = true, onClick = onDismiss)
                        MenuRow(if (controller.showFps) "Show FPS: On" else "Show FPS: Off", theme) { onFps(!controller.showFps) }
                        MenuRow("Edit layout", theme, onClick = onEdit)
                        MenuRow("Reset game", theme) { controller.reset(); onDismiss() }
                        MenuRow("Quit game", theme) { onDismiss(); onQuit() }
                    }
                }
            }
        }
    }
}

/** Frames per second, top-left over the game. Shows the speed too while fast forward is on. */
@Composable
private fun FpsBadge(controller: PlayerController, modifier: Modifier) {
    val text = buildString {
        append("${controller.fps} FPS")
        if (controller.fastForward) append(" · ×${controller.fastSpeed}")
    }
    Text(
        text, modifier.clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 6.dp, vertical = 2.dp),
        color = Color(0xFF7CFC9A), fontSize = 12.sp, fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun MenuLabel(text: String, theme: ControllerTheme, modifier: Modifier = Modifier) =
    Text(text, modifier, color = theme.panelText, fontWeight = FontWeight.Bold, fontSize = 14.sp)

@Composable
private fun Choice(label: String, on: Boolean, theme: ControllerTheme, modifier: Modifier, onClick: () -> Unit) {
    val sh = RoundedCornerShape(8.dp)
    Box(
        modifier.height(42.dp).clip(sh)
            .background(if (on) theme.tool else theme.panelText.copy(alpha = 0.08f))
            .border(if (on) 3.dp else 1.dp, if (on) theme.panelText else theme.panelText.copy(alpha = 0.3f), sh)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (on) theme.panel else theme.panelText, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp) }
}

/** Small preview of a theme: its background with the d-pad colour and the A button. */
@Composable
fun ThemeSwatch(th: ControllerTheme, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val sh = RoundedCornerShape(8.dp)
    Box(
        modifier.clip(sh).background(th.background).border(if (on) 3.dp else 1.dp, if (on) th.tool else th.border, sh)
            .semantics { contentDescription = th.name }.clickable(onClick = onClick),
    ) {
        Box(Modifier.align(Alignment.CenterStart).padding(start = 9.dp).size(18.dp, 6.dp).background(th.dpad))
        Box(Modifier.align(Alignment.CenterStart).padding(start = 15.dp).size(6.dp, 18.dp).background(th.dpad))
        Row(Modifier.align(Alignment.CenterEnd).padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            listOf("B", "A").forEach { l ->
                Box(Modifier.size(12.dp).clip(CircleShape).background(th.face[l]?.first ?: th.fill).border(1.dp, th.border, CircleShape))
            }
        }
    }
}

@Composable
private fun MenuRow(label: String, theme: ControllerTheme, primary: Boolean = false, onClick: () -> Unit) {
    val sh = RoundedCornerShape(8.dp)
    Box(
        Modifier.fillMaxWidth().height(46.dp).clip(sh)
            .background(if (primary) theme.tool else Color.Transparent)
            .border(1.dp, if (primary) theme.tool else theme.panelText.copy(alpha = 0.3f), sh).clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) { Text(label, color = if (primary) theme.panel else theme.panelText, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
}
