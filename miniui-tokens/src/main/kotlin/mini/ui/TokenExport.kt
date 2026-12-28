package mini.ui

import java.io.File
import java.util.Locale

/** 在构建时导出 JSON；Android 渲染层直接使用 Kotlin 定义。 */
object TokenExport {
    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size == 1) { "Usage: TokenExport <output.json>" }
        File(args.single()).apply {
            parentFile?.mkdirs()
            writeText(render())
        }
    }

    internal fun render(): String {
        val d = MiniTokens.Dark.dimensions
        check(d == MiniTokens.Light.dimensions) { "Dark and Light dimensions must match" }
        val m = MiniTokens.Dark.motion
        check(m == MiniTokens.Light.motion) { "Dark and Light motion tokens must match" }
        val dp = linkedMapOf(
            "spaceXs" to d.spaceXs, "spaceSm" to d.spaceSm, "spaceMd" to d.spaceMd,
            "touchMin" to d.touchMin, "radius" to d.radius, "mediaRadius" to d.mediaRadius,
            "pageMargin" to d.pageMargin, "mediaGap" to d.mediaGap,
        )
        val sp = linkedMapOf("title" to d.titleSp, "body" to d.bodySp, "caption" to d.captionSp)
        val percent = linkedMapOf("roundHorizontal" to d.roundHorizontalPercent, "roundVertical" to d.roundVerticalPercent)
        val layout = linkedMapOf<String, Number>(
            "minimumTwoColumnContentWidthDp" to MiniLayout.MIN_TWO_COLUMN_WIDTH_DP,
            "maximumTwoColumnFontScale" to MiniLayout.MAX_TWO_COLUMN_FONT_SCALE,
        )
        val motionDurations = linkedMapOf(
            "pageEnter" to m.pageEnterMs, "pageExit" to m.pageExitMs, "minSettle" to m.minSettleMs,
            "dialogEnter" to m.dialogEnterMs, "dialogExit" to m.dialogExitMs, "stateFade" to m.stateFadeMs,
            "press" to m.pressMs, "release" to m.releaseMs,
        )
        val motionOffsets = linkedMapOf("enter" to m.enterOffsetDp)
        val motionAlpha = linkedMapOf<String, Number>("enterStart" to m.enterStartAlpha)
        val motionScale = linkedMapOf<String, Number>("dialogEnter" to m.dialogEnterScale, "press" to m.pressScale)
        val dialogDim = linkedMapOf<String, Number>("dark" to m.dialogDimDark, "light" to m.dialogDimLight)
        return buildString {
            appendLine("{")
            appendLine("  \"schemaVersion\": 2,")
            appendLine("  \"colorFormat\": \"#AARRGGBB\",")
            appendLine("  \"dark\": ${colors(MiniTokens.Dark.colors)},")
            appendLine("  \"light\": ${colors(MiniTokens.Light.colors)},")
            appendLine("  \"dimensionsDp\": ${numberObject(dp)},")
            appendLine("  \"textSp\": ${numberObject(sp)},")
            appendLine("  \"safeMarginPercent\": ${numberObject(percent)},")
            appendLine("  \"layout\": ${numberObject(layout)},")
            appendLine("  \"motion\": {")
            appendLine("    \"durationsMs\": ${numberObject(motionDurations)},")
            appendLine("    \"offsetsDp\": ${numberObject(motionOffsets)},")
            appendLine("    \"alpha\": ${numberObject(motionAlpha)},")
            appendLine("    \"scale\": ${numberObject(motionScale)},")
            appendLine("    \"dialogDim\": ${numberObject(dialogDim)},")
            appendLine("    \"easings\": {")
            appendLine("      \"standard\": ${easing(m.standardEasing)},")
            appendLine("      \"enter\": ${easing(m.enterEasing)},")
            appendLine("      \"exit\": ${easing(m.exitEasing)}")
            appendLine("    }")
            appendLine("  },")
            appendLine("  \"primaryGradient\": {")
            appendLine("    \"dark\": ${gradient(MiniTokens.Dark.gradient)},")
            appendLine("    \"light\": ${gradient(MiniTokens.Light.gradient)}")
            appendLine("  }")
            appendLine("}")
        }
    }

    private fun colors(c: MiniColors) = linkedMapOf(
        "background" to c.background, "surface" to c.surface, "onBackground" to c.onBackground,
        "onSurface" to c.onSurface, "muted" to c.muted, "accent" to c.accent, "onAccent" to c.onAccent,
        "outline" to c.outline, "focus" to c.focus, "danger" to c.danger, "pressOverlay" to c.pressOverlay,
        "neutralRipple" to c.neutralRipple,
    ).entries.joinToString(",\n", "{\n", "\n  }") { (role, value) -> "    \"$role\": ${hex(value)}" }

    private fun numberObject(values: Map<String, Number>) = values.entries.joinToString(", ", "{", "}") { (key, value) ->
        if (value is Float) require(value.isFinite()) { "Non-finite value for $key: $value" }
        if (value is Double) require(value.isFinite()) { "Non-finite value for $key: $value" }
        "\"$key\": $value"
    }

    private fun easing(e: MiniEasing): String =
        numberObject(linkedMapOf<String, Number>("x1" to e.x1, "y1" to e.y1, "x2" to e.x2, "y2" to e.y2))

    private fun gradient(g: MiniGradient?): String {
        if (g == null) return "null"
        require(g.angleDegrees.isFinite()) { "angleDegrees must be finite" }
        return "{\"angleDegreesCss\": ${g.angleDegrees}, \"stops\": [" +
            "{\"offset\": 0, \"color\": ${hex(g.startColor)}}, {\"offset\": 1, \"color\": ${hex(g.endColor)}}]}"
    }

    private fun hex(argb: Int) = String.format(Locale.ROOT, "\"#%08X\"", argb)
}
