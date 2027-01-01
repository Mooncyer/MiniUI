package mini.ui.sample

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import kotlin.math.min

internal data class Fixture(val scene: Int, val album: Int, val note: Int, val body: Int, val day: Int)

internal val fixtures = arrayOf(
    Fixture(0, S.album_ridge, S.note_ridge, S.body_ridge, 28),
    Fixture(1, S.album_line, S.note_line, S.body_line, 27),
    Fixture(2, S.album_tide, S.note_tide, S.body_tide, 25),
    Fixture(3, S.album_orchard, S.note_orchard, S.body_orchard, 24),
    Fixture(4, S.album_greenhouse, S.note_greenhouse, S.body_greenhouse, 23),
    Fixture(5, S.album_desert, S.note_desert, S.body_desert, 22),
    Fixture(6, S.album_harbor, S.note_harbor, S.body_harbor, 20),
    Fixture(7, S.album_observatory, S.note_observatory, S.body_observatory, 19),
    Fixture(8, S.album_cascade, S.note_cascade, S.body_cascade, 18),
    Fixture(9, S.album_station, S.note_station, S.body_station, 17),
    Fixture(10, S.album_valley, S.note_valley, S.body_valley, 16),
    Fixture(11, S.album_moon, S.note_moon, S.body_moon, 14),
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
        val cList = IntArray(cmdCount + 20)
        val pList = ArrayList<Path>(cmdCount + 20)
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
                        lineTo((x + h / 4).toFloat(), (y - h / 3).toFloat())
                        lineTo((x + h / 6).toFloat(), (y - h / 3).toFloat())
                        lineTo((x + h / 3).toFloat(), y.toFloat())
                        lineTo((x - h / 3).toFloat(), y.toFloat())
                        lineTo((x - h / 6).toFloat(), (y - h / 3).toFloat())
                        lineTo((x - h / 4).toFloat(), (y - h / 3).toFloat())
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
                5 -> {
                    val x = u(p++)
                    val y = u(p++)
                    box(0xFF604632.toInt(), x - 3, y - 31, x + 3, y)
                    oval(0xFF5D6B50.toInt(), x, y - 29, 17, 15)
                    oval(0xFF7B8160.toInt(), x - 8, y - 32, 9, 9)
                    oval(0xFFF3A454.toInt(), x - 7, y - 30, 3, 3)
                    oval(0xFFF7BD60.toInt(), x + 5, y - 25, 4, 4)
                    oval(0xFFD78343.toInt(), x + 7, y - 36, 3, 3)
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
