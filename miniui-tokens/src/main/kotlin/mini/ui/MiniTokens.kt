package mini.ui

/** 除明确标记为叠加层的颜色外，所有颜色角色均为不透明 ARGB。 */
data class MiniColors(
    val background: Int,
    val surface: Int,
    val onBackground: Int,
    val onSurface: Int,
    val muted: Int,
    val accent: Int,
    val onAccent: Int,
    val outline: Int,
    val focus: Int,
    val danger: Int,
    val pressOverlay: Int,
    val neutralRipple: Int,
)

/** 使用 CSS 角度的双色标渐变。正上方为 0°，角度顺时针增加。 */
data class MiniGradient(val angleDegrees: Float, val startColor: Int, val endColor: Int) {
    init {
        require(angleDegrees.isFinite()) { "angleDegrees must be finite" }
    }
}

/** 尺寸默认以 dp 为单位，以 `Sp` 或 `Percent` 结尾的字段除外。 */
data class MiniDimensions(
    val spaceXs: Int = 4,
    val spaceSm: Int = 8,
    val spaceMd: Int = 12,
    val touchMin: Int = 48,
    val radius: Int = 12,
    val mediaRadius: Int = 14,
    val titleSp: Int = 20,
    val bodySp: Int = 14,
    val captionSp: Int = 12,
    val pageMargin: Int = 12,
    val roundHorizontalPercent: Int = 14,
    val roundVerticalPercent: Int = 16,
    val mediaGap: Int = 8,
) {
    init {
        require(spaceXs >= 0 && spaceSm >= 0 && spaceMd >= 0 && pageMargin >= 0 && mediaGap >= 0) {
            "Spacing dimensions must be non-negative"
        }
        require(touchMin > 0) { "touchMin must be positive" }
        require(radius >= 0 && mediaRadius >= 0) { "Corner radius must be non-negative" }
        require(titleSp > 0 && bodySp > 0 && captionSp > 0) { "Text sizes must be positive" }
        require(roundHorizontalPercent in 0..49 && roundVerticalPercent in 0..49) {
            "Round safe margin percent must be in 0..49"
        }
    }
}

data class MiniTokens(
    val colors: MiniColors,
    val dimensions: MiniDimensions = MiniDimensions(),
    val isDark: Boolean,
    val gradient: MiniGradient? = null,
) {
    companion object {
        val Dark = MiniTokens(
            isDark = true,
            colors = MiniColors(
                background = 0xFF000000.toInt(), surface = 0xFF1C1F22.toInt(),
                onBackground = 0xFFF1F4F7.toInt(), onSurface = 0xFFF1F4F7.toInt(),
                muted = 0xFFADB7C1.toInt(), accent = 0xFFA1C4FD.toInt(), onAccent = 0xFF15223A.toInt(),
                outline = 0xFF64717E.toInt(), focus = 0xFFA1C4FD.toInt(), danger = 0xFFFFB4AB.toInt(),
                pressOverlay = 0x29000000, neutralRipple = 0x22FFFFFF,
            ),
            gradient = MiniGradient(120f, 0xFFA1C4FD.toInt(), 0xFFC2E9FB.toInt()),
        )

        val Light = MiniTokens(
            isDark = false,
            colors = MiniColors(
                background = 0xFFF5F7FA.toInt(), surface = 0xFFFFFFFF.toInt(),
                onBackground = 0xFF192027.toInt(), onSurface = 0xFF192027.toInt(),
                muted = 0xFF53606D.toInt(), accent = 0xFF2456A1.toInt(), onAccent = 0xFFFFFFFF.toInt(),
                outline = 0xFF74808F.toInt(), focus = 0xFF2456A1.toInt(), danger = 0xFF9E2926.toInt(),
                pressOverlay = 0x24FFFFFF, neutralRipple = 0x18000000,
            ),
        )
    }
}

object MiniLayout {
    const val MIN_TWO_COLUMN_WIDTH_DP = 176f
    const val MAX_TWO_COLUMN_FONT_SCALE = 1.3f

    /** 输入宽度为扣除安全边距后的实测内容宽度。 */
    fun columns(availableWidthDp: Float, fontScale: Float, round: Boolean): Int =
        if (!round && availableWidthDp.isFinite() && fontScale.isFinite() &&
            availableWidthDp >= MIN_TWO_COLUMN_WIDTH_DP && fontScale in 0f..MAX_TWO_COLUMN_FONT_SCALE &&
            fontScale > 0f
        ) 2 else 1
}
