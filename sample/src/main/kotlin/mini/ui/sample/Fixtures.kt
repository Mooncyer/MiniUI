package mini.ui.sample

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import kotlin.math.min

internal enum class Art { RIDGE, LINE, TIDE, ORCHARD, GREENHOUSE, DESERT, HARBOR, OBSERVATORY, CASCADE, STATION, VALLEY, MOON }

internal data class Fixture(val art: Art, val album: Int, val note: Int, val body: Int, val day: Int)

internal val fixtures = listOf(
    Fixture(Art.RIDGE, R.string.album_ridge, R.string.note_ridge, R.string.body_ridge, 28),
    Fixture(Art.LINE, R.string.album_line, R.string.note_line, R.string.body_line, 27),
    Fixture(Art.TIDE, R.string.album_tide, R.string.note_tide, R.string.body_tide, 25),
    Fixture(Art.ORCHARD, R.string.album_orchard, R.string.note_orchard, R.string.body_orchard, 24),
    Fixture(Art.GREENHOUSE, R.string.album_greenhouse, R.string.note_greenhouse, R.string.body_greenhouse, 23),
    Fixture(Art.DESERT, R.string.album_desert, R.string.note_desert, R.string.body_desert, 22),
    Fixture(Art.HARBOR, R.string.album_harbor, R.string.note_harbor, R.string.body_harbor, 20),
    Fixture(Art.OBSERVATORY, R.string.album_observatory, R.string.note_observatory, R.string.body_observatory, 19),
    Fixture(Art.CASCADE, R.string.album_cascade, R.string.note_cascade, R.string.body_cascade, 18),
    Fixture(Art.STATION, R.string.album_station, R.string.note_station, R.string.body_station, 17),
    Fixture(Art.VALLEY, R.string.album_valley, R.string.note_valley, R.string.body_valley, 16),
    Fixture(Art.MOON, R.string.album_moon, R.string.note_moon, R.string.body_moon, 14)
)

internal fun coverArt(art: Art): Drawable = CoverArt(art)

// 原创 4:3 场景。每个 Drawable 只构建一次几何图形，不在 draw() 中构建。
private class CoverArt(art: Art) : Drawable() {
    private data class Layer(val color: Int, val path: Path)
    private val layers = buildList<Layer> {
        fun shape(color: Int, path: Path.() -> Unit) { add(Layer(color or (0xff shl 24), Path().apply(path))) }
        fun plane(color: Int) = box(color, 0, 0, 160, 120)
        fun oval(color: Int, x: Int, y: Int, r: Int, ry: Int = r) = shape(color) {
            addOval((x-r).toFloat(), (y-ry).toFloat(), (x+r).toFloat(), (y+ry).toFloat(), Path.Direction.CW)
        }
        fun poly(color: Int, vararg points: Int) = shape(color) {
            moveTo(points[0].toFloat(), points[1].toFloat())
            for (i in 2 until points.size step 2) lineTo(points[i].toFloat(), points[i+1].toFloat())
            close()
        }
        fun tree(x: Int, y: Int, h: Int, color: Int) = poly(color, x, y-h, x+h/4, y-h/3, x+h/6, y-h/3, x+h/3, y, x-h/3, y, x-h/6, y-h/3, x-h/4, y-h/3)
        when (art) {
            Art.RIDGE -> {
                plane(0x8db2cc)
                oval(0xf6e8d1, 119, 32, 14)
                poly(0x647d9d, 0,83, 23,48, 47,70, 81,24, 116,62, 133,49, 160,78, 160,120, 0,120)
                poly(0xe5edec, 41,78, 81,24, 116,62, 94,51, 87,61, 78,48, 66,61, 58,61)
                poly(0x384b61, 0,96, 29,80, 51,94, 82,72, 113,92, 143,65, 160,79, 160,120, 0,120)
                poly(0x233444, 0,99, 25,98, 46,110, 77,100, 113,110, 137,93, 160,98, 160,120, 0,120)
                for (x in 8..38 step 10) tree(x, 113, 16 + x % 9, 0x162933)
                for (x in 128..157 step 9) tree(x, 118, 14 + x % 9, 0x162933)
            }
            Art.LINE -> {
                plane(0x303750)
                box(0x423d59, 0, 57, 160, 120)
                poly(0x191f32, 0,120, 0,77, 61,57, 160,61, 160,120)
                poly(0xb27657, 0,105, 159,82, 160,85, 0,109)
                poly(0x726875, 0,114, 159,91, 160,92, 0,117)
                poly(0xc86e59, 22,71, 53,50, 137,50, 152,57, 152,76, 37,94, 22,89)
                poly(0xe29367, 22,71, 53,50, 137,50, 151,56, 55,63)
                poly(0xf1c893, 26,74, 46,66, 46,78, 26,86)
                for (x in 56..133 step 15) {
                    val y = 65 - ((x - 56) / 12)
                    box(0xf6cf99, x, y, x+10, y+9)
                }
                box(0xc4a58a, 134, 23, 136, 51)
                oval(0xffdfa3, 135, 21, 5)
            }
            Art.TIDE -> {
                plane(0x55999d)
                poly(0x76c2bc, 0,14, 46,0, 135,0, 112,31, 134,51, 93,65, 50,48, 0,68)
                poly(0xaed9ca, 0,30, 25,15, 72,17, 95,5, 59,22, 33,20, 0,35)
                poly(0x36525b, 0,76, 40,65, 66,71, 102,49, 160,55, 160,120, 0,120)
                poly(0x58666b, 0,91, 36,81, 69,86, 113,67, 160,71, 160,120, 0,120)
                oval(0x253e4a, 79, 97, 33, 14)
                oval(0x4e9894, 77, 95, 26, 10)
                oval(0x85bcad, 67, 94, 12, 2)
                oval(0x385761, 138, 88, 16, 6)
                oval(0x86afa5, 137, 87, 9, 2)
            }
            Art.ORCHARD -> {
                plane(0xf8c895)
                poly(0xd09674, 0,72, 34,59, 77,70, 121,42, 160,57, 160,120, 0,120)
                poly(0x92785b, 0,92, 40,78, 87,92, 123,74, 160,77, 160,120, 0,120)
                poly(0xd9ad74, 35,120, 90,91, 116,83, 93,96, 79,120)
                for ((x,y) in listOf(19 to 88, 52 to 101, 121 to 88, 144 to 109)) {
                    box(0x604632, x-3, y-31, x+3, y)
                    oval(0x5d6b50, x, y-29, 17, 15)
                    oval(0x7b8160, x-8, y-32, 9)
                    oval(0xf3a454, x-7, y-30, 3)
                    oval(0xf7bd60, x+5, y-25, 4)
                    oval(0xd78343, x+7, y-36, 3)
                }
            }
            Art.GREENHOUSE -> {
                plane(0xa2bd9a)
                poly(0x637d69, 0,74, 30,55, 63,67, 99,35, 160,73, 160,120, 0,120)
                poly(0x496452, 0,93, 160,81, 160,120, 0,120)
                poly(0xd3d4ad, 21,60, 58,34, 118,34, 143,56, 143,97, 21,105)
                poly(0x94ad9a, 26,62, 58,40, 115,40, 135,60, 135,93, 26,99)
                poly(0x547168, 26,65, 72,58, 135,62, 135,93, 26,99)
                poly(0x789482, 26,62, 58,40, 74,56, 72,98, 26,99)
                for (x in 38..131 step 18) box(0xd8d9b5, x, 60, x+2, 96)
                box(0xd8d9b5, 26, 76, 137, 78)
                box(0xe4deb6, 72, 55, 76, 101)
                poly(0xa39670, 0,120, 72,101, 76,101, 50,120)
            }
            Art.DESERT -> {
                plane(0xeeb58e)
                oval(0xf8d6a0, 112, 29, 22)
                poly(0xb87a69, 0,69, 44,40, 69,56, 103,46, 160,67, 160,120, 0,120)
                poly(0xd49973, 0,70, 48,66, 93,74, 144,63, 160,66, 160,120, 0,120)
                poly(0xefc496, 0,81, 43,74, 82,80, 116,73, 160,78, 160,120, 0,120)
                poly(0x8b6a65, 41,120, 83,81, 98,77, 91,82, 79,120)
                poly(0xe8bc90, 59,120, 77,95, 80,94, 67,120)
                box(0x604f4d, 115, 72, 118, 99)
                box(0x796456, 108, 70, 126, 80)
                poly(0xe2b88c, 114,74, 120,74, 117,77)
            }
            Art.HARBOR -> {
                plane(0x536976)
                oval(0xe5b99b, 111, 38, 14)
                poly(0x394f63, 0,62, 31,49, 55,61, 89,53, 134,60, 160,55, 160,120, 0,120)
                box(0x466a76, 0, 70, 160, 120)
                poly(0xe9c294, 37,54, 132,43, 132,47, 37,57)
                poly(0x22343e, 0,84, 39,77, 64,83, 83,91, 0,94)
                poly(0xd0beb0, 23,82, 28,57, 37,57, 41,80)
                poly(0xa96663, 26,56, 33,49, 41,56)
                box(0xffd29a, 31, 55, 36, 59)
                poly(0x222d3b, 96,90, 133,90, 126,97, 104,97)
                poly(0xaab5af, 114,72, 114,89, 101,89)
                box(0x72979a, 87, 104, 124, 106)
                box(0x83a0a1, 12, 100, 36, 101)
            }
            Art.OBSERVATORY -> {
                plane(0x293b59)
                oval(0xe5d0a3, 117, 28, 13)
                oval(0x293b59, 123, 23, 12)
                for ((x,y) in listOf(15 to 26, 38 to 17, 50 to 34, 72 to 22, 143 to 27, 91 to 33, 25 to 42, 132 to 46)) oval(0xdad0af,x,y,1)
                poly(0x3e5069, 0,79, 34,64, 61,72, 95,57, 133,72, 160,64, 160,120, 0,120)
                box(0xb5a398, 41, 78, 112, 101)
                oval(0xb5a398, 75, 77, 33, 21)
                poly(0xdfc4a9, 49,77, 64,61, 82,59, 72,78)
                poly(0x50617a, 76,77, 86,60, 96,64, 89,79)
                box(0xecac69, 95, 83, 103, 94)
                poly(0x203044, 0,109, 48,99, 70,100, 96,96, 160,103, 160,120, 0,120)
            }
            Art.CASCADE -> {
                plane(0x92b9b2)
                poly(0x607d73, 0,44, 49,22, 81,38, 111,23, 160,52, 160,120, 0,120)
                poly(0x344d4d, 0,65, 34,44, 96,50, 160,41, 160,120, 0,120)
                poly(0xaad1c1, 64,46, 103,48, 87,61, 87,81, 74,88, 64,88, 72,75, 74,57)
                poly(0x6b9f96, 39,86, 94,83, 105,92, 87,95, 84,111, 107,120, 37,120, 53,111, 63,93)
                poly(0xc8e4d7, 76,55, 87,53, 79,62, 82,72, 75,86, 63,87, 72,77, 72,62)
                for (x in 9..41 step 12) tree(x, 104, 19 + x % 13, 0x243d3a)
                for (x in 120..156 step 12) tree(x, 109, 19 + x % 15, 0x253e39)
            }
            Art.STATION -> {
                plane(0x847e8e)
                poly(0x595468, 0,72, 106,52, 160,65, 160,120, 0,120)
                poly(0x292e42, 0,44, 86,38, 160,64, 160,70, 81,48, 0,58)
                for (x in 12..142 step 28) {
                    val y = 49 + x / 10
                    box(0x38384c,x,y,x+3,94)
                    oval(0xd6b188,x+1,y+2,3,2)
                }
                poly(0x4e4a5f, 0,111, 160,82, 160,96, 47,120, 0,120)
                poly(0xac8e8e, 0,109, 160,82, 160,85, 0,112)
                for (x in 7..159 step 13) poly(0x9d94a6,x,67,x+2,67,x-3,87,x-4,87)
                oval(0xaa8998, 55, 110, 17, 2)
            }
            Art.VALLEY -> {
                plane(0xa8b6a3)
                poly(0x798f83, 0,62, 26,36, 67,62, 112,30, 160,61, 160,120, 0,120)
                poly(0x526f62, 0,68, 38,52, 84,79, 124,50, 160,70, 160,120, 0,120)
                poly(0x385648, 0,81, 40,67, 68,79, 87,86, 145,67, 160,77, 160,120, 0,120)
                poly(0xa88e68, 43,120, 68,106, 66,96, 102,83, 108,84, 76,97, 81,109, 67,120)
                for (x in 5..48 step 9) tree(x, 114, 22 + x % 19, 0x243d35)
                for (x in 118..158 step 10) tree(x, 117, 25 + x % 13, 0x243d35)
                box(0xe6b767, 96, 91, 98, 100)
            }
            Art.MOON -> {
                plane(0x746b86)
                oval(0xf3d1ac, 94, 42, 23)
                oval(0xeabfa3, 88, 39, 7, 5)
                oval(0xe2b59d, 101, 51, 6, 3)
                poly(0x615872, 0,78, 42,53, 73,72, 127,58, 160,71, 160,120, 0,120)
                poly(0x444661, 0,95, 54,73, 92,78, 133,73, 160,65, 160,120, 0,120)
                poly(0x2e344c, 0,98, 33,92, 70,87, 120,101, 160,88, 160,120, 0,120)
                for (x in 3..41 step 7) tree(x, 116, 15 + x % 9, 0x242b41)
                for (x in 125..156 step 8) tree(x, 118, 15 + x % 9, 0x242b41)
            }
        }
    }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var drawableAlpha = 255

    override fun draw(canvas: Canvas) {
        val scale = min(bounds.width() / 160f, bounds.height() / 120f)
        if (scale <= 0f) return
        val save = canvas.save()
        canvas.translate(bounds.left + (bounds.width() - 160f * scale) / 2f, bounds.top + (bounds.height() - 120f * scale) / 2f)
        canvas.scale(scale, scale)
        for (index in layers.indices) {
            val layer = layers[index]
            paint.color = layer.color
            paint.alpha = drawableAlpha
            canvas.drawPath(layer.path, paint)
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

    private fun MutableList<Layer>.box(color: Int, x1: Int, y1: Int, x2: Int, y2: Int) {
        add(Layer(color or (0xff shl 24), Path().apply { addRect(x1.toFloat(), y1.toFloat(), x2.toFloat(), y2.toFloat(), Path.Direction.CW) }))
    }
}
