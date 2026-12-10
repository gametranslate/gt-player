package us.gametranslate.player.play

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import com.swordfish.libretrodroid.GLRetroView
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import us.gametranslate.player.emu.GameSystem
import us.gametranslate.player.ui.GtColors
import us.gametranslate.player.ui.Glyph
import us.gametranslate.player.ui.GlyphIcon
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalView
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min

// Layout follows mockup/source/Play.dc.html: 844x390 design, 216-unit side panels, game centred.
private const val DESIGN_H = 390f
private const val PANEL_W = 216f
private const val GAME_MARGIN = 15f
private const val MIN_UNIT = 0.85f

private val Line = GtColors.Gold.copy(alpha = 0.55f)
private val Fill = GtColors.Cream.copy(alpha = 0.10f)
private val FillPressed = GtColors.Cream.copy(alpha = 0.34f)

/** Short buzz on press when the player turned it on in Settings. */
private val LocalBuzz = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
fun PlayerScreen(
    system: GameSystem, retroView: GLRetroView, controller: PlayerController, onQuit: () -> Unit,
    opacity: Float = 1f, haptics: Boolean = true,
) {
    var controlsVisible by remember { mutableStateOf(true) }
    var menuOpen by remember { mutableStateOf(false) }
    val view = LocalView.current
    val buzz: () -> Unit = if (haptics) ({ view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }) else ({})

    CompositionLocalProvider(LocalBuzz provides buzz) {
    BoxWithConstraints(Modifier.fillMaxSize().background(GtColors.PlayBg)) {
        val w = maxWidth.value
        val h = maxHeight.value
        // The game keeps its size; controls shrink to fit the side panels instead.
        var unit = min(h / DESIGN_H, 1.35f)
        var gameH = h - 2 * GAME_MARGIN * unit
        var gameW = gameH * system.aspect
        val side = (w - gameW) / 2
        // Controls may shrink to 85% at most (keeps touch targets near 44dp); past that the game gives way a little.
        if (side < PANEL_W * unit) unit = maxOf(side / PANEL_W, MIN_UNIT)
        if (gameW > w - 2 * PANEL_W * unit) { // very narrow screen: only now shrink the game
            gameW = w - 2 * PANEL_W * unit
            gameH = gameW / system.aspect
        }
        val u = unit

        Box(
            Modifier
                .align(Alignment.Center)
                .size(gameW.dp, gameH.dp)
                .clip(RoundedCornerShape(4.dp))
        ) {
            AndroidView(factory = { retroView }, modifier = Modifier.fillMaxSize())
            controller.notice?.let { NoticeBar(it, u, controller::undoLast, Modifier.align(Alignment.BottomCenter)) }
        }

        // Left panel
        Panel(u, Alignment.CenterStart, opacity) {
            ToolIcon(16f, 16f, u, "Menu", onClick = { menuOpen = true }) { MenuGlyph() }
            if (controlsVisible) {
                if (system.hasLR) Bumper("L", 72f, 16f, u, left = true) { controller.key(KeyEvent.KEYCODE_BUTTON_L1, it) }
                DPad(38f, 88f, u, controller::dpad)
                if (system.hasSelect) Pill("Select", 60f, 256f, u) { controller.key(KeyEvent.KEYCODE_BUTTON_SELECT, it) }
                Tool("Save", Glyph.Save, 16f, 330f, 88f, u, onClick = { controller.save() })
                HoldTool("Load", Glyph.Load, 112f, 330f, 88f, u, onHeld = { controller.load() })
            }
        }
        // Right panel
        Panel(u, Alignment.CenterEnd, opacity) {
            ToolIcon(156f, 16f, u, if (controlsVisible) "Hide on-screen controls" else "Show on-screen controls",
                onClick = { controlsVisible = !controlsVisible }) { EyeGlyph(crossed = controlsVisible) }
            if (controlsVisible) {
                if (system.hasLR) Bumper("R", 16f, 16f, u, left = false) { controller.key(KeyEvent.KEYCODE_BUTTON_R1, it) }
                FaceButtons(30f, 80f, u, system.hasXY, controller::key)
                Pill("Start", 60f, 256f, u) { controller.key(KeyEvent.KEYCODE_BUTTON_START, it) }
                Tool(if (controller.fastForward) "Fast forward on" else "Fast forward ×2", Glyph.Fast, 16f, 330f, 184f, u,
                    active = controller.fastForward, onClick = { controller.toggleFastForward() })
            }
        }
    }

    }
    if (menuOpen) PlayerMenu(controller, onDismiss = { menuOpen = false }, onQuit = onQuit)
}

/** A 216x390 design box scaled by [u], pinned to the left or right edge. */
@Composable
private fun BoxScope.Panel(u: Float, align: Alignment, opacity: Float, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.align(align).size((PANEL_W * u).dp, (DESIGN_H * u).dp).alpha(opacity), content = content)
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
    fill: Color = Fill, pressedFill: Color = FillPressed, border: Color = Line, textColor: Color = GtColors.Cream,
    fontSize: Float = 15f, onChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val buzz = LocalBuzz.current
    Box(
        Modifier
            .at(x, y, u)
            .size(w.du(u), h.du(u))
            .clip(shape)
            .background(if (pressed) pressedFill else fill)
            .border((2f * u).coerceAtLeast(1f).dp, border, shape)
            .semantics { contentDescription = label }
            .holdInput { pressed = it; if (it) buzz(); onChange(it) },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = textColor, fontWeight = FontWeight.ExtraBold, fontSize = (fontSize * u).sp)
    }
}

@Composable
private fun Bumper(label: String, x: Float, y: Float, u: Float, left: Boolean, onChange: (Boolean) -> Unit) {
    val big = 22f * u; val small = 8f * u
    val shape = if (left) RoundedCornerShape(big.dp, small.dp, small.dp, small.dp)
    else RoundedCornerShape(small.dp, big.dp, small.dp, small.dp)
    GameButton(label, x, y, 128f, 44f, u, shape, fill = GtColors.Cream.copy(alpha = 0.08f), onChange = onChange)
}

@Composable
private fun Pill(label: String, x: Float, y: Float, u: Float, onChange: (Boolean) -> Unit) =
    GameButton(label, x, y, 96f, 44f, u, RoundedCornerShape(50), fill = Color.Transparent, fontSize = 13f, onChange = onChange)

@Composable
private fun FaceButtons(x: Float, y: Float, u: Float, hasXY: Boolean, key: (Int, Boolean) -> Unit) {
    Box(Modifier.at(x, y, u).size(156f.du(u))) {
        fun aButton(px: Float, py: Float): @Composable () -> Unit = {
            GameButton("A", px, py, 52f, 52f, u, CircleShape, fill = GtColors.Yellow, pressedFill = Color(0xFFFFD873),
                border = GtColors.Yellow, textColor = GtColors.OnYellow, fontSize = 16f) { key(KeyEvent.KEYCODE_BUTTON_A, it) }
        }
        fun plain(label: String, code: Int, px: Float, py: Float): @Composable () -> Unit = {
            GameButton(label, px, py, 52f, 52f, u, CircleShape, fontSize = 16f) { key(code, it) }
        }
        if (hasXY) {
            plain("X", KeyEvent.KEYCODE_BUTTON_X, 52f, 0f)()
            plain("Y", KeyEvent.KEYCODE_BUTTON_Y, 0f, 52f)()
            aButton(104f, 52f)()
            plain("B", KeyEvent.KEYCODE_BUTTON_B, 52f, 104f)()
        } else {
            // Two-button systems: B low-left, A high-right, same size and diagonal as the 4-button layout.
            plain("B", KeyEvent.KEYCODE_BUTTON_B, 18f, 70f)()
            aButton(86f, 34f)()
        }
    }
}

/** 8-way d-pad: one touch area, direction follows the finger (slide between directions without lifting). */
@Composable
private fun DPad(x: Float, y: Float, u: Float, onDir: (Float, Float) -> Unit) {
    var dir by remember { mutableStateOf(0 to 0) }
    val buzz = LocalBuzz.current
    Box(
        Modifier
            .at(x, y, u)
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
            Box(Modifier.at(px, py, u).size(s.du(u)).clip(r).background(if (on) FillPressed else GtColors.Cream.copy(alpha = 0.14f)))
        arm(47f, 0f, dir.second < 0)
        arm(0f, 47f, dir.first < 0)
        Box(Modifier.at(47f, 47f, u).size(s.du(u)).background(GtColors.Cream.copy(alpha = 0.14f)))
        arm(94f, 47f, dir.first > 0)
        arm(47f, 94f, dir.second > 0)
    }
}

@Composable
private fun ToolIcon(x: Float, y: Float, u: Float, label: String, onClick: () -> Unit, glyph: @Composable () -> Unit) {
    val shape = RoundedCornerShape((8f * u).dp)
    Box(
        Modifier.at(x, y, u).size(44f.du(u)).clip(shape).border((2f * u).dp, Line, shape)
            .semantics { contentDescription = label }.clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.size(20f.du(u))) { glyph() } }
}

@Composable
private fun MenuGlyph() = Canvas(Modifier.fillMaxSize()) {
    val sw = size.width * 0.12f
    for (f in listOf(0.29f, 0.5f, 0.71f)) {
        drawLine(GtColors.Cream, Offset(size.width * 0.17f, size.height * f), Offset(size.width * 0.83f, size.height * f), sw, StrokeCap.Round)
    }
}

@Composable
private fun EyeGlyph(crossed: Boolean) = Canvas(Modifier.fillMaxSize()) {
    val sw = size.width * 0.1f
    val p = Path().apply {
        moveTo(size.width * 0.08f, size.height * 0.5f)
        quadraticTo(size.width * 0.5f, size.height * 0.0f, size.width * 0.92f, size.height * 0.5f)
        quadraticTo(size.width * 0.5f, size.height * 1.0f, size.width * 0.08f, size.height * 0.5f)
    }
    drawPath(p, GtColors.Cream, style = Stroke(sw))
    drawCircle(GtColors.Cream, size.width * 0.1f, center, style = Stroke(sw))
    if (crossed) drawLine(GtColors.Cream, Offset(size.width * 0.15f, size.height * 0.85f), Offset(size.width * 0.85f, size.height * 0.15f), sw, StrokeCap.Round)
}

private val ToolShape = RoundedCornerShape(8.dp)

@Composable
private fun Tool(label: String, glyph: Glyph, x: Float, y: Float, w: Float, u: Float, active: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.at(x, y, u).size(w.du(u), 44f.du(u)).clip(ToolShape)
            .background(GtColors.Yellow.copy(alpha = if (active) 0.35f else 0.12f))
            .border((2f * u).dp, GtColors.Yellow, ToolShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { ToolLabel(label, glyph, u) }
}

@Composable
private fun ToolLabel(label: String, glyph: Glyph, u: Float) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((7f * u).dp)) {
        GlyphIcon(glyph, GtColors.Yellow, (15f * u).dp)
        Text(label, color = GtColors.Yellow, fontWeight = FontWeight.ExtraBold, fontSize = (13f * u).sp)
    }
}

/** Must be held ~0.5 s; a ring runs around the button while held. Prevents loading by accident. */
@Composable
private fun HoldTool(label: String, glyph: Glyph, x: Float, y: Float, w: Float, u: Float, onHeld: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    Box(
        Modifier.at(x, y, u).size(w.du(u), 44f.du(u)).clip(ToolShape)
            .background(GtColors.Yellow.copy(alpha = 0.12f))
            .border((2f * u).dp, GtColors.Yellow.copy(alpha = 0.6f), ToolShape)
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
                    drawPath(seg, GtColors.Cream, style = Stroke(3f * density * u, cap = StrokeCap.Round))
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
private fun NoticeBar(n: PlayerController.Notice, u: Float, onUndo: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier
            .padding(bottom = (12f * u).dp)
            .height(40.dp)
            .clip(shape)
            .background(GtColors.PlayBg.copy(alpha = 0.92f))
            .border(1.dp, GtColors.Gold.copy(alpha = 0.6f), shape)
            .padding(start = 14.dp, end = if (n.canUndo) 6.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(n.text, color = GtColors.Cream, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        if (n.canUndo) {
            Box(
                Modifier.height(30.dp).clip(RoundedCornerShape(6.dp)).background(GtColors.Yellow)
                    .clickable(onClick = onUndo).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) { Text("Undo", color = GtColors.OnYellow, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold) }
        }
    }
}

@Composable
private fun PlayerMenu(controller: PlayerController, onDismiss: () -> Unit, onQuit: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        val shape = RoundedCornerShape(12.dp)
        Column(
            Modifier.width(320.dp).clip(shape).background(GtColors.Panel).border(3.dp, GtColors.Gold, shape).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Save slot", color = GtColors.Cream, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (s in 1..4) {
                    val on = controller.slot == s
                    val sh = RoundedCornerShape(8.dp)
                    Box(
                        Modifier.size(64.dp, 44.dp).clip(sh)
                            .background(if (on) GtColors.Yellow else GtColors.Panel2)
                            .border(if (on) 3.dp else 1.dp, if (on) GtColors.OnYellow else GtColors.GoldDim, sh)
                            .clickable { controller.slot = s },
                        contentAlignment = Alignment.Center,
                    ) { Text("$s", color = if (on) GtColors.OnYellow else GtColors.Cream, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }
                }
            }
            MenuRow("Reset game") { controller.reset(); onDismiss() }
            MenuRow("Quit game") { onDismiss(); onQuit() }
        }
    }
}

@Composable
private fun MenuRow(label: String, onClick: () -> Unit) {
    val sh = RoundedCornerShape(8.dp)
    Box(
        Modifier.width(288.dp).height(48.dp).clip(sh).border(1.dp, GtColors.GoldDim, sh).clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) { Text(label, color = GtColors.Cream, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
}
