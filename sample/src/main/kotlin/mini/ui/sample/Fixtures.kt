package mini.ui.sample

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import kotlin.math.min

internal data class SwatchFixture(val scene: Int, val title: Int, val subtitle: Int)

internal val swatchFixtures = arrayOf(
    SwatchFixture(0, S.swatch_waves, S.swatch_waves_sub),
    SwatchFixture(1, S.swatch_grid, S.swatch_grid_sub),
    SwatchFixture(2, S.swatch_rings, S.swatch_rings_sub),
    SwatchFixture(3, S.swatch_bars, S.swatch_bars_sub),
    SwatchFixture(4, S.swatch_diagonal, S.swatch_diagonal_sub),
    SwatchFixture(5, S.swatch_tiles, S.swatch_tiles_sub),
)

internal fun coverArt(context: Context, scene: Int): Drawable = CoverArt(Str.covers(context), scene)

private class CoverArt(data: ByteArray, scene: Int) : Drawable() {
    private val colors: IntArray
    private val paths: Array<Path>
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var drawableAlpha = 255

    init {
        fun u(idx: Int) = data[idx].toInt() and 0xFF
        val palCount = u(0)
        var pos = 1
        val palette = IntArray(palCount) {
            val rgb = (u(pos) shl 16) or (u(pos + 1) shl 8) or u(pos + 2) or (0xFF shl 24)
            pos += 3
            rgb
        }
        val sceneCount = u(pos++)
        var targetOff = pos
        for (i in 0 until sceneCount) {
            val len = (u(pos) shl 8) or u(pos + 1)
            pos += 2
            if (i == scene) targetOff = pos
            pos += len
        }
        var p = targetOff
        val cmdCount = u(p++)
        val cList = IntArray(cmdCount)
        val pList = ArrayList<Path>(cmdCount)
        var count = 0
        fun add(color: Int, path: Path) {
            cList[count++] = color
            pList.add(path)
        }
        fun box(color: Int, x1: Int, y1: Int, x2: Int, y2: Int) =
            add(color, Path().apply { addRect(x1.toFloat(), y1.toFloat(), x2.toFloat(), y2.toFloat(), Path.Direction.CW) })
        fun oval(color: Int, x: Int, y: Int, rx: Int, ry: Int) =
            add(color, Path().apply { addOval((x - rx).toFloat(), (y - ry).toFloat(), (x + rx).toFloat(), (y + ry).toFloat(), Path.Direction.CW) })

        for (i in 0 until cmdCount) {
            when (u(p++)) {
                0 -> box(palette[u(p++)], 0, 0, 160, 120)
                1 -> box(palette[u(p++)], u(p++), u(p++), u(p++), u(p++))
                2 -> oval(palette[u(p++)], u(p++), u(p++), u(p++), u(p++))
                3 -> {
                    val col = palette[u(p++)]
                    val x = u(p++)
                    val y = u(p++)
                    val h = u(p++)
                    add(col, Path().apply {
                        moveTo(x.toFloat(), (y - h).toFloat())
                        lineTo((x + h / 3).toFloat(), y.toFloat())
                        lineTo((x - h / 3).toFloat(), y.toFloat())
                        close()
                    })
                }
                4 -> {
                    val col = palette[u(p++)]
                    val n = u(p++)
                    add(col, Path().apply {
                        moveTo(u(p++).toFloat(), u(p++).toFloat())
                        for (j in 1 until n) lineTo(u(p++).toFloat(), u(p++).toFloat())
                        close()
                    })
                }
            }
        }
        colors = cList.copyOf(count)
        paths = pList.toTypedArray()
    }

    override fun draw(canvas: Canvas) {
        val scale = min(bounds.width() / 160f, bounds.height() / 120f)
        if (scale <= 0f) return
        val save = canvas.save()
        canvas.translate(bounds.left + (bounds.width() - 160f * scale) / 2f, bounds.top + (bounds.height() - 120f * scale) / 2f)
        canvas.scale(scale, scale)
        for (i in paths.indices) {
            paint.color = colors[i]
            paint.alpha = drawableAlpha
            canvas.drawPath(paths[i], paint)
        }
        canvas.restoreToCount(save)
    }

    override fun getIntrinsicWidth() = 160
    override fun getIntrinsicHeight() = 120
    override fun setAlpha(alpha: Int) { drawableAlpha = alpha; invalidateSelf() }
    override fun getAlpha() = drawableAlpha
    override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter; invalidateSelf() }
    @Deprecated("Deprecated Android drawable metadata")
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}
