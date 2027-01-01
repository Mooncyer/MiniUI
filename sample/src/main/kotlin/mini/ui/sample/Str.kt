package mini.ui.sample

import android.content.Context
import android.os.Build
import java.io.DataInputStream
import java.util.Locale

internal object Str {
    private var zhTable: Array<String>? = null
    private var enTable: Array<String>? = null
    private var coverData: ByteArray? = null

    fun locale(context: Context): Locale {
        val c = context.resources.configuration
        return if (Build.VERSION.SDK_INT >= 24) c.locales[0] else @Suppress("DEPRECATION") c.locale
    }

    private fun skipFully(inp: DataInputStream, count: Int) {
        var rem = count
        while (rem > 0) {
            val s = inp.skipBytes(rem)
            if (s <= 0) break
            rem -= s
        }
    }

    fun covers(context: Context): ByteArray {
        coverData?.let { return it }
        return context.assets.open("s.bin").use { raw ->
            val inp = DataInputStream(raw)
            val buf = ByteArray(inp.readUnsignedShort())
            inp.readFully(buf)
            coverData = buf
            buf
        }
    }

    private fun load(context: Context, en: Boolean): Array<String> {
        val cached = if (en) enTable else zhTable
        if (cached != null) return cached
        val table = context.assets.open("s.bin").use { raw ->
            val inp = DataInputStream(raw)
            val coverLen = inp.readUnsignedShort()
            if (coverData == null) {
                val buf = ByteArray(coverLen)
                inp.readFully(buf)
                coverData = buf
            } else {
                skipFully(inp, coverLen)
            }
            val count = inp.readUnsignedShort()
            if (en) {
                for (i in 0 until count) skipFully(inp, inp.readUnsignedShort())
            }
            Array(count) {
                val buf = ByteArray(inp.readUnsignedShort())
                inp.readFully(buf)
                String(buf, Charsets.UTF_8)
            }
        }
        if (en) enTable = table else zhTable = table
        return table
    }

    fun get(context: Context, id: Int): String = load(context, locale(context).language == "en")[id]
}

internal fun Context.s(id: Int): String = Str.get(this, id)
internal fun Context.s(id: Int, vararg args: Any?): String = String.format(Str.locale(this), Str.get(this, id), *args)
