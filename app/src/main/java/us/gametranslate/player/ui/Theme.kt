package us.gametranslate.player.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import us.gametranslate.player.R

/** Night fantasy palette: deep purple, warm gold frames, cream text (style picked by the owner, milestone 5). */
object GtColors {
    val BgTop = Color(0xFF3A1F52)
    val BgBottom = Color(0xFF140A20)
    /** Card and panel fill. */
    val Panel = Color(0xFF2A1840)
    /** Inputs, code boxes, pressed rows. */
    val Panel2 = Color(0xFF3A2554)
    /** Hard drop shadow under framed things. */
    val Shadow = Color(0xFF0C0614)
    val Gold = Color(0xFFE6B66E)
    /** Thin lines and inactive borders. */
    val GoldDim = Color(0xFF7A5B86)
    val Cream = Color(0xFFF7EAD5)
    val TextSub = Color(0xFFC9B5D8)
    /** Pixel headings (sunset orange). */
    val Accent = Color(0xFFF2A65A)
    val Yellow = Color(0xFFF6C453)
    val OnYellow = Color(0xFF2A1238)
    val OkFg = Color(0xFF93E2AA)
    val OkBg = Color(0xFF1F3B2E)
    val WarnFg = Color(0xFFFFB46E)
    val WarnBg = Color(0xFF45261C)
    val PlayBg = Color(0xFF150B20)
}

object GtFonts {
    /** Press Start 2P (OFL) for small pixel headings: GT PLAYER, RIGHT ROM, DONE… */
    val Pixel = FontFamily(Font(R.font.press_start_2p))

    /** Inter variable font (OFL); weight axis works on Android 8+, older devices show regular. */
    @OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
    val Inter = FontFamily(
        listOf(400, 500, 600, 700, 800).map { w ->
            Font(R.font.inter, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
        }
    )
}

@Composable
fun GtTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = GtColors.Yellow,
            onPrimary = GtColors.OnYellow,
            secondary = GtColors.Gold,
            background = GtColors.BgBottom,
            surface = GtColors.Panel,
            onBackground = GtColors.Cream,
            onSurface = GtColors.Cream,
            outline = GtColors.GoldDim,
        ),
        typography = androidx.compose.material3.Typography().let { t ->
            t.copy(
                bodyLarge = t.bodyLarge.copy(fontFamily = GtFonts.Inter),
                bodyMedium = t.bodyMedium.copy(fontFamily = GtFonts.Inter),
                bodySmall = t.bodySmall.copy(fontFamily = GtFonts.Inter),
                labelLarge = t.labelLarge.copy(fontFamily = GtFonts.Inter),
                titleMedium = t.titleMedium.copy(fontFamily = GtFonts.Inter),
            )
        },
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides GtColors.Cream, content = content,
        )
    }
}
