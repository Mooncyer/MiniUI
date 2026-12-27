package mini.ui.consumercheck

import android.app.Activity
import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import mini.ui.CrownDispatcher
import mini.ui.CrownMode
import mini.ui.MiniButtonStyle
import mini.ui.MiniConfirmStyle
import mini.ui.MiniStatus
import mini.ui.MiniTokens
import mini.ui.MiniUi

class ConsumerActivity : Activity() {
    private val crown = CrownDispatcher(CrownMode.STANDARD)
    private var toggleState = true
    private var sliderValue = 3
    private var selectedTheme = 0
    private var activeDialog: Dialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render(savedInstanceState?.getBoolean("light") ?: false)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("light", selectedTheme == 1)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        activeDialog?.setOnDismissListener(null)
        activeDialog?.dismiss()
        activeDialog = null
        crown.target = null
        super.onDestroy()
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
        crown.dispatch(event) || super.dispatchGenericMotionEvent(event)

    private fun render(light: Boolean) {
        selectedTheme = if (light) 1 else 0
        val tokens = if (light) MiniTokens.Light else MiniTokens.Dark
        val ui = MiniUi(this, tokens)
        val page = ui.page()
        val scroll = ScrollView(this).apply { isFillViewport = true }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val icon = ui.iconButton(ColorDrawable(tokens.colors.onSurface), getString(R.string.confirm)) {
                render(!light)
            }
            addView(ui.header(getString(R.string.title), action = icon))
            addView(ui.radioGroup(listOf(getString(R.string.dark), getString(R.string.light)), selectedTheme) {
                render(it == 1)
            })
            addView(ui.switchRow(getString(R.string.toggle_option), toggleState) { toggleState = it })
            addView(ui.seekRow(getString(R.string.seek_option), 1..5, sliderValue) { sliderValue = it })
            addView(ui.row(getString(R.string.row_title), getString(R.string.row_subtitle), onLongClick = { true }) {})
            addView(createMediaPreview(this@ConsumerActivity, ui, listOf(getString(R.string.media_title)), tokens))
            addView(ui.status(MiniStatus.EMPTY, getString(R.string.empty_status)))
            addView(ui.button(getString(if (light) R.string.dark else R.string.light), useGradient = true) {
                render(!light)
            })
            addView(ui.button(getString(R.string.confirm_action), MiniButtonStyle.SECONDARY) {
                activeDialog?.dismiss()
                activeDialog = ui.confirm(
                    getString(R.string.confirm_action),
                    getString(R.string.confirm_message),
                    getString(R.string.confirm),
                    getString(R.string.cancel),
                    destructive = true,
                    style = if (light) MiniConfirmStyle.FULLSCREEN else MiniConfirmStyle.CARD,
                ) {}
                activeDialog?.show()
            })
        }
        scroll.addView(content, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        page.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        crown.target = scroll
        setContentView(page)
    }
}
