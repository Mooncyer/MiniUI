package mini.ui.consumercheck

import android.app.Activity
import android.os.Bundle
import android.widget.ScrollView
import mini.ui.MiniTokens
import mini.ui.MiniUi

class ConsumerActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render(false)
    }

    private fun render(light: Boolean) {
        val ui = MiniUi(this, if (light) MiniTokens.Light else MiniTokens.Dark)
        val page = ui.page()
        val content = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            addView(ui.header(getString(R.string.title)))
            addView(ui.button(getString(if (light) R.string.dark else R.string.light), useGradient = true) {
                render(!light)
            })
        }
        page.addView(ScrollView(this).apply { isFillViewport = true; addView(content) })
        setContentView(page)
    }
}
