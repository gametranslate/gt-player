package us.gametranslate.player.play

import android.content.Context
import androidx.compose.ui.graphics.Color
import org.json.JSONObject
import us.gametranslate.player.emu.GameSystem

/** Colours of the on-screen controller. */
data class ControllerTheme(
    val id: String,
    val name: String,
    /** Screen around the game. */
    val background: Color,
    val fill: Color,
    val fillPressed: Color,
    val border: Color,
    val text: Color,
    /** Face buttons: fill and label colour, by label. */
    val face: Map<String, Pair<Color, Color>>,
    val dpad: Color,
    /** Save / Load / Fast forward. */
    val tool: Color,
    val toolText: Color,
    /** Menu dialog, notice bar. */
    val panel: Color,
    val panelText: Color,
) {
    companion object {
        private val Cream = Color(0xFFF7EAD5)
        private val Gold = Color(0xFFE6B66E)
        private val Yellow = Color(0xFFF6C453)
        private val Ink = Color(0xFF2A1238)

        val NightGold = ControllerTheme(
            "night_gold", "Night Gold", Color(0xFF150B20),
            Cream.copy(alpha = 0.10f), Cream.copy(alpha = 0.34f), Gold.copy(alpha = 0.55f), Cream,
            mapOf("A" to (Yellow to Ink)), Cream.copy(alpha = 0.14f), Yellow, Yellow,
            Color(0xFF2A1840), Cream,
        )

        /** Grey brick handheld: dark d-pad, magenta A/B. */
        val ClassicGray = ControllerTheme(
            "classic_gray", "Classic Gray", Color(0xFFC6C3BC),
            Color(0xFF8E8B86).copy(alpha = 0.35f), Color(0xFF6E6B66).copy(alpha = 0.6f), Color(0xFF55524D), Color(0xFF2B2A33),
            mapOf("A" to (Color(0xFF9B2257) to Color.White), "B" to (Color(0xFF9B2257) to Color.White),
                "X" to (Color(0xFF7A1C47) to Color.White), "Y" to (Color(0xFF7A1C47) to Color.White)),
            Color(0xFF2B2B2B), Color(0xFF3B3F8C), Color(0xFF3B3F8C),
            Color(0xFFE4E1DA), Color(0xFF2B2A33),
        )

        /** Light grey 16-bit console: four coloured face buttons. */
        val Super16 = ControllerTheme(
            "super16", "Super 16", Color(0xFFD9D9E1),
            Color(0xFFA9A9B6).copy(alpha = 0.35f), Color(0xFF8C8C9C).copy(alpha = 0.6f), Color(0xFF6E6E80), Color(0xFF2C2C38),
            mapOf("A" to (Color(0xFFD33A3A) to Color.White), "B" to (Color(0xFFE8C33A) to Color(0xFF2C2C38)),
                "X" to (Color(0xFF3060C8) to Color.White), "Y" to (Color(0xFF2E9A4A) to Color.White)),
            Color(0xFF3A3A44), Color(0xFF5B4BA8), Color(0xFF5B4BA8),
            Color(0xFFF0F0F5), Color(0xFF2C2C38),
        )

        /** Deep red with gold trim, like the 8-bit family console. */
        val FamicomRed = ControllerTheme(
            "famicom_red", "Famicom Red", Color(0xFF4A0E12),
            Color(0xFFF3E3C0).copy(alpha = 0.10f), Color(0xFFF3E3C0).copy(alpha = 0.32f), Color(0xFFD9A441), Color(0xFFF3E3C0),
            mapOf("A" to (Color(0xFFC9302C) to Color(0xFFF3E3C0)), "B" to (Color(0xFFC9302C) to Color(0xFFF3E3C0)),
                "X" to (Color(0xFF8E1B1B) to Color(0xFFF3E3C0)), "Y" to (Color(0xFF8E1B1B) to Color(0xFFF3E3C0))),
            Color(0xFFD9A441).copy(alpha = 0.38f), Color(0xFFD9A441), Color(0xFFD9A441),
            Color(0xFF5E1418), Color(0xFFF3E3C0),
        )

        val all = listOf(NightGold, ClassicGray, Super16, FamicomRed)
        fun byId(id: String?) = all.firstOrNull { it.id == id } ?: NightGold
    }
}

enum class Side { Left, Right }

/** One control's place in its 216 × 390 side panel (design units), and its size factor. */
data class Placement(val x: Float, val y: Float, val scale: Float = 1f)

/** The movable controls. [w]/[h] are the design size at scale 1. */
enum class Control(val side: Side, val w: Float, val h: Float, val label: String) {
    Menu(Side.Left, 44f, 44f, "Menu"),
    L(Side.Left, 128f, 44f, "L"),
    DPad(Side.Left, 140f, 140f, "D-pad"),
    Select(Side.Left, 96f, 44f, "Select"),
    Save(Side.Left, 88f, 44f, "Save"),
    Load(Side.Left, 88f, 44f, "Load"),
    Hide(Side.Right, 44f, 44f, "Hide"),
    R(Side.Right, 128f, 44f, "R"),
    Face(Side.Right, 156f, 156f, "Buttons"),
    Start(Side.Right, 96f, 44f, "Start"),
    Fast(Side.Right, 184f, 44f, "Fast forward");

    fun shownFor(s: GameSystem) = when (this) {
        L, R -> s.hasLR
        Select -> s.hasSelect
        else -> true
    }
}

object ControllerLayout {
    const val PANEL_W = 216f
    const val PANEL_H = 390f
    const val MIN_SCALE = 0.7f
    const val MAX_SCALE = 1.5f

    /** The mockup layout (Play.dc.html). */
    val defaults: Map<Control, Placement> = mapOf(
        Control.Menu to Placement(16f, 16f), Control.L to Placement(72f, 16f), Control.DPad to Placement(38f, 88f),
        Control.Select to Placement(60f, 256f), Control.Save to Placement(16f, 330f), Control.Load to Placement(112f, 330f),
        Control.Hide to Placement(156f, 16f), Control.R to Placement(16f, 16f), Control.Face to Placement(30f, 80f),
        Control.Start to Placement(60f, 256f), Control.Fast to Placement(16f, 330f),
    )

    /** Keeps a control fully inside its panel. */
    fun clamp(c: Control, p: Placement): Placement {
        val s = p.scale.coerceIn(MIN_SCALE, MAX_SCALE)
        return Placement(p.x.coerceIn(0f, PANEL_W - c.w * s), p.y.coerceIn(0f, PANEL_H - c.h * s), s)
    }

    fun toJson(map: Map<Control, Placement>): JSONObject = JSONObject().apply {
        map.forEach { (c, p) -> put(c.name, JSONObject().put("x", p.x.toDouble()).put("y", p.y.toDouble()).put("scale", p.scale.toDouble())) }
    }

    /** Unknown controls are ignored and values are clamped, so a shared file can't break the screen. */
    fun fromJson(j: JSONObject): Map<Control, Placement> = Control.entries.mapNotNull { c ->
        val o = j.optJSONObject(c.name) ?: return@mapNotNull null
        val x = o.optDouble("x", Double.NaN); val y = o.optDouble("y", Double.NaN)
        if (x.isNaN() || y.isNaN()) null else c to clamp(c, Placement(x.toFloat(), y.toFloat(), o.optDouble("scale", 1.0).toFloat()))
    }.toMap()
}

/** Saved layouts (one per system) and the chosen theme. */
class LayoutStore(context: Context) {
    private val prefs = context.getSharedPreferences("controller", Context.MODE_PRIVATE)

    var themeId: String
        get() = prefs.getString("theme", ControllerTheme.NightGold.id)!!
        set(v) = prefs.edit().putString("theme", v).apply()

    /** The saved layout, falling back to the default for each control. */
    fun layout(system: GameSystem): Map<Control, Placement> {
        val saved = prefs.getString("layout_${system.name}", null)
            ?.let { runCatching { ControllerLayout.fromJson(JSONObject(it)) }.getOrNull() } ?: emptyMap()
        return ControllerLayout.defaults + saved
    }

    fun save(system: GameSystem, layout: Map<Control, Placement>) {
        val changed = layout.filter { (c, p) -> ControllerLayout.defaults[c] != p }
        prefs.edit().apply {
            if (changed.isEmpty()) remove("layout_${system.name}") else putString("layout_${system.name}", ControllerLayout.toJson(changed).toString())
        }.apply()
    }

    fun resetAll() {
        prefs.edit().apply { GameSystem.entries.forEach { remove("layout_${it.name}") } }.apply()
    }

    /** A shareable file: theme plus every system's layout that differs from the default. */
    fun export(): String {
        val systems = JSONObject()
        GameSystem.entries.forEach { s ->
            prefs.getString("layout_${s.name}", null)?.let { systems.put(s.name, JSONObject(it)) }
        }
        return JSONObject().put("format", FORMAT).put("version", 1).put("theme", themeId).put("systems", systems).toString(2)
    }

    /** Returns how many system layouts were imported. */
    fun import(text: String): Int {
        val j = JSONObject(text)
        require(j.optString("format") == FORMAT) { "This is not a GT Player layout file" }
        j.optString("theme").takeIf { t -> ControllerTheme.all.any { it.id == t } }?.let { themeId = it }
        val systems = j.optJSONObject("systems") ?: return 0
        var n = 0
        GameSystem.entries.forEach { s ->
            systems.optJSONObject(s.name)?.let { save(s, ControllerLayout.defaults + ControllerLayout.fromJson(it)); n++ }
        }
        return n
    }

    companion object { const val FORMAT = "gt-player-layout" }
}
