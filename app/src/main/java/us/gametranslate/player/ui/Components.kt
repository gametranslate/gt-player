package us.gametranslate.player.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import us.gametranslate.player.emu.GameSystem

val R8 = RoundedCornerShape(8.dp)
val R10 = RoundedCornerShape(10.dp)

/** Hard offset shadow: a dark block drawn [depth] below the element, like the frames in the style reference. */
@Composable
private fun Shadowed(depth: Dp, shape: RoundedCornerShape, modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.padding(bottom = depth)) {
        Box(Modifier.matchParentSize().offset(y = depth).clip(shape).background(GtColors.Shadow))
        Box(Modifier.fillMaxWidth(), content = content)
    }
}

/** Night sky gradient. The painted pixel scene from the artist can go behind it later. */
@Composable
fun GtBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(GtColors.BgTop, GtColors.BgBottom))),
        content = content,
    )
}

/** Main action: yellow, dark border, hard drop, 52dp high. */
@Composable
fun PrimaryButton(label: String, modifier: Modifier = Modifier, icon: Glyph? = null, enabled: Boolean = true, onClick: () -> Unit) {
    Shadowed(3.dp, R8, modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(52.dp).clip(R8)
                .background(if (enabled) GtColors.Yellow else GtColors.Panel2)
                .border(3.dp, if (enabled) GtColors.OnYellow else GtColors.GoldDim, R8)
                .clickable(enabled = enabled, onClick = onClick),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val fg = if (enabled) GtColors.OnYellow else GtColors.TextSub
            icon?.let { GlyphIcon(it, fg, 20.dp) }
            Text(label, color = fg, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

/** Secondary action: panel fill with a gold frame, 48dp high. */
@Composable
fun SecondaryButton(label: String, modifier: Modifier = Modifier, icon: Glyph? = null, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().height(48.dp).clip(R8).background(GtColors.Panel)
            .border(2.dp, if (enabled) GtColors.Gold else GtColors.GoldDim, R8)
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (enabled) GtColors.Cream else GtColors.TextSub
        icon?.let { GlyphIcon(it, fg, 18.dp) }
        Text(label, color = fg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

/** Big framed card for results (RIGHT ROM, NOT THIS ROM…). */
@Composable
fun HeroCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Shadowed(4.dp, R10, modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().clip(R10).background(GtColors.Panel).border(3.dp, GtColors.Gold, R10)
                .padding(horizontal = 16.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

/** A framed section: 2dp gold border on the panel colour. */
@Composable
fun Section(modifier: Modifier = Modifier, border: Color = GtColors.Gold, fill: Color = GtColors.Panel, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(R10).background(fill).border(2.dp, border, R10).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
fun PixelHeading(text: String, size: Int = 10, color: Color = GtColors.Accent, modifier: Modifier = Modifier) =
    Text(text, fontFamily = GtFonts.Pixel, fontSize = size.sp, color = color, lineHeight = (size * 1.4f).sp, modifier = modifier)

/** Small pixel tag with the system name, as on the card art. */
@Composable
fun SystemTag(system: GameSystem, big: Boolean = false, modifier: Modifier = Modifier) {
    Text(
        system.label, fontFamily = GtFonts.Pixel, fontSize = if (big) 9.sp else 8.sp, color = GtColors.OnYellow,
        modifier = modifier.clip(RoundedCornerShape(4.dp)).background(GtColors.Yellow)
            .padding(horizontal = if (big) 7.dp else 6.dp, vertical = if (big) 6.dp else 5.dp),
    )
}

/** Card art: the post's image when available, else a checker pattern. */
@Composable
fun GameArt(url: String?, system: GameSystem?, height: Dp, modifier: Modifier = Modifier, frame: Boolean = false, tagBig: Boolean = false) {
    val shape = RoundedCornerShape(if (frame) 8.dp else 6.dp)
    Box(
        modifier.fillMaxWidth().height(height).clip(shape)
            .then(if (frame) Modifier.border(3.dp, GtColors.Gold, shape) else Modifier)
            .drawBehind { drawChecker() },
    ) {
        val bmp = rememberRemoteImage(url)
        if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (system != null) SystemTag(system, tagBig, Modifier.padding(if (tagBig) 8.dp else 6.dp))
    }
}

private fun DrawScope.drawChecker() {
    drawRect(Color(0xFF2E1C46))
    val s = 8.dp.toPx()
    val c = Color(0xFF3B2659)
    var y = 0f; var row = 0
    while (y < size.height) {
        var x = if (row % 2 == 0) 0f else s
        while (x < size.width) { drawRect(c, Offset(x, y), Size(s, s)); x += 2 * s }
        y += s; row++
    }
}

@Composable
internal fun BackLink(label: String, onClick: () -> Unit) {
    Row(
        Modifier.height(44.dp).clip(R8).clickable(onClick = onClick).padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlyphIcon(Glyph.Back, GtColors.Cream, 20.dp)
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = GtColors.Cream, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun MonoBox(text: String) = Text(
    text, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp,
    color = GtColors.Cream,
    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(GtColors.Panel2).padding(horizontal = 10.dp, vertical = 8.dp),
)

@Composable
internal fun FootNote(text: String, modifier: Modifier = Modifier) = Text(
    text, fontSize = 12.sp, lineHeight = 18.sp, color = GtColors.TextSub, textAlign = TextAlign.Center,
    modifier = modifier.fillMaxWidth().padding(top = 8.dp),
)

/** Square 44dp icon button with a gold frame. */
@Composable
fun IconTile(glyph: Glyph, label: String, modifier: Modifier = Modifier, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier.size(44.dp).clip(R8).background(if (filled) GtColors.Yellow else GtColors.Panel)
            .border(2.dp, if (filled) GtColors.OnYellow else GtColors.Gold, R8)
            .semantics { contentDescription = label }.clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { GlyphIcon(glyph, if (filled) GtColors.OnYellow else GtColors.Cream, 20.dp) }
}

@Composable
internal fun StatusChip(text: String, ok: Boolean, modifier: Modifier = Modifier) = Text(
    text, fontSize = 12.sp, fontWeight = FontWeight.Bold,
    color = if (ok) GtColors.OkFg else GtColors.OnYellow,
    modifier = modifier.clip(RoundedCornerShape(5.dp)).background(if (ok) GtColors.OkBg else GtColors.Yellow)
        .padding(horizontal = 8.dp, vertical = 6.dp),
)

@Composable
internal fun ToggleRow(label: String, detail: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(R8).clickable { onChange(!on) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            detail?.let { Text(it, fontSize = 12.sp, color = GtColors.TextSub, lineHeight = 16.sp) }
        }
        // Pixel-style switch
        Box(
            Modifier.size(48.dp, 28.dp).clip(RoundedCornerShape(6.dp)).background(if (on) GtColors.Yellow else GtColors.Panel2)
                .border(2.dp, if (on) GtColors.OnYellow else GtColors.GoldDim, RoundedCornerShape(6.dp)),
            contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart,
        ) {
            Box(Modifier.padding(4.dp).size(18.dp).clip(RoundedCornerShape(3.dp)).background(if (on) GtColors.OnYellow else GtColors.TextSub))
        }
    }
}

enum class Glyph { Back, Plus, Play, Refresh, Download, Check, Warn, Save, Load, Fast, Search, Trash, Link }

/** Line icons drawn on a 24-unit grid, so no icon library is needed. */
@Composable
fun GlyphIcon(glyph: Glyph, color: Color, size: Dp) = Canvas(Modifier.size(size)) {
    val k = this.size.width / 24f
    fun p(x: Float, y: Float) = Offset(x * k, y * k)
    val stroke = Stroke(2.4f * k, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun line(vararg pts: Pair<Float, Float>) {
        val path = Path().apply { pts.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * k, y * k) else lineTo(x * k, y * k) } }
        drawPath(path, color, style = stroke)
    }
    when (glyph) {
        Glyph.Back -> line(15f to 5f, 8f to 12f, 15f to 19f)
        Glyph.Plus -> { line(12f to 5f, 12f to 19f); line(5f to 12f, 19f to 12f) }
        Glyph.Play -> drawPath(Path().apply { moveTo(7 * k, 4.5f * k); lineTo(7 * k, 19.5f * k); lineTo(19 * k, 12 * k); close() }, color)
        Glyph.Refresh -> {
            drawArc(color, 0f, 300f, false, p(4f, 4f), Size(16 * k, 16 * k), style = stroke)
            line(20f to 4f, 20f to 11f, 13f to 11f)
        }
        Glyph.Download -> { line(12f to 4f, 12f to 15f); line(7f to 10f, 12f to 15f, 17f to 10f); line(5f to 20f, 19f to 20f) }
        Glyph.Check -> line(5f to 12.5f, 10f to 17.5f, 19f to 6.5f)
        Glyph.Warn -> {
            drawPath(Path().apply { moveTo(12 * k, 3 * k); lineTo(22 * k, 20 * k); lineTo(2 * k, 20 * k); close() }, color, style = stroke)
            line(12f to 9f, 12f to 14f); drawCircle(color, 1.4f * k, p(12f, 17f))
        }
        Glyph.Save -> {
            drawRoundRect(color, p(4f, 4f), Size(16 * k, 16 * k), androidx.compose.ui.geometry.CornerRadius(2 * k), style = stroke)
            line(8f to 4f, 8f to 9f, 15f to 9f, 15f to 4f); line(8f to 20f, 8f to 14f, 16f to 14f, 16f to 20f)
        }
        Glyph.Load -> { line(12f to 4f, 12f to 15f); line(7f to 10f, 12f to 15f, 17f to 10f); line(5f to 20f, 19f to 20f) }
        Glyph.Fast -> {
            drawPath(Path().apply { moveTo(3 * k, 6 * k); lineTo(3 * k, 18 * k); lineTo(12 * k, 12 * k); close() }, color)
            drawPath(Path().apply { moveTo(12 * k, 6 * k); lineTo(12 * k, 18 * k); lineTo(21 * k, 12 * k); close() }, color)
        }
        Glyph.Search -> { drawCircle(color, 6.5f * k, p(10.5f, 10.5f), style = stroke); line(15.5f to 15.5f, 20f to 20f) }
        Glyph.Trash -> { line(4f to 7f, 20f to 7f); line(9f to 7f, 9f to 4f, 15f to 4f, 15f to 7f); line(6f to 7f, 7f to 20f, 17f to 20f, 18f to 7f) }
        Glyph.Link -> { line(14f to 4f, 20f to 4f, 20f to 10f); line(20f to 4f, 11f to 13f); line(18f to 14f, 18f to 20f, 4f to 20f, 4f to 6f, 10f to 6f) }
    }
}

/** Hard drop shadow drawn under the element (outside its bounds), for framed cards. */
fun Modifier.hardShadow(depth: Dp = 3.dp, radius: Dp = 10.dp) = drawBehind {
    drawRoundRect(
        GtColors.Shadow, Offset(0f, depth.toPx()), size,
        androidx.compose.ui.geometry.CornerRadius(radius.toPx()),
    )
}
