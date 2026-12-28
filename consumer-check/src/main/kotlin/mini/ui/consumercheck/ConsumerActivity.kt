package mini.ui.consumercheck

import android.app.Activity
import android.app.Dialog
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import mini.ui.CrownDispatcher
import mini.ui.CrownMode
import mini.ui.MiniAction
import mini.ui.MiniButtonStyle
import mini.ui.MiniConfirmStyle
import mini.ui.MiniDragFrame
import mini.ui.MiniStatus
import mini.ui.MiniTokens
import mini.ui.MiniTransitions
import mini.ui.MiniUi

class ConsumerActivity : Activity() {
    private val crown = CrownDispatcher(CrownMode.STANDARD)
    private val dragFrame = MiniDragFrame(horizontal = true)
    private var toggleState = true
    private var sliderValue = 3
    private var selectedTheme = 0
    private var activeDialog: Dialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render(savedInstanceState?.getBoolean("light") ?: intent.getBooleanExtra("light", false))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("light", selectedTheme == 1)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        dragFrame.cancel()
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
        val icon = ui.iconButton(ColorDrawable(tokens.colors.onSurface), getString(R.string.confirm)) {
            render(!light)
        }
        val scaffold = ui.scrollPage(getString(R.string.title), action = icon, onTitleClick = {})
        val content = scaffold.body
        content.addView(ui.sectionHeader(getString(R.string.title)))
        content.addView(ui.radioGroup(listOf(getString(R.string.dark), getString(R.string.light)), selectedTheme) {
            render(it == 1)
        })
        content.addView(ui.switchRow(getString(R.string.toggle_option), toggleState) { toggleState = it })
        content.addView(ui.seekRow(getString(R.string.seek_option), 1..5, sliderValue) { sliderValue = it })
        content.addView(ui.textField(hint = getString(R.string.row_title)))
        val leadingSize = (24 * resources.displayMetrics.density).toInt()
        content.addView(ui.itemRow(
            getString(R.string.row_title),
            getString(R.string.row_subtitle),
            leading = View(this).apply {
                layoutParams = android.view.ViewGroup.LayoutParams(leadingSize, leadingSize)
                setBackgroundColor(tokens.colors.accent)
            },
            onLongClick = { true },
        ) {})
        content.addView(createMediaPreview(this@ConsumerActivity, ui, listOf(getString(R.string.media_title)), tokens))
        content.addView(ui.status(MiniStatus.EMPTY, getString(R.string.empty_status)))
        content.addView(ui.button(getString(if (light) R.string.dark else R.string.light), useGradient = true) {
            render(!light)
        })
        content.addView(ui.button(getString(R.string.confirm_action), MiniButtonStyle.SECONDARY) {
            activeDialog?.dismiss()
            activeDialog = ui.dialog(
                title = getString(R.string.confirm_action),
                content = ui.textField(hint = getString(R.string.confirm_message)),
                actions = listOf(
                    MiniAction(getString(R.string.confirm), MiniButtonStyle.DANGER) {},
                    MiniAction(getString(R.string.cancel), MiniButtonStyle.SECONDARY) {},
                ),
                style = if (light) MiniConfirmStyle.FULLSCREEN else MiniConfirmStyle.CARD,
            )
            activeDialog?.show()
        })
        crown.target = scaffold.scroll
        setContentView(scaffold.page)
        MiniTransitions.enterFadeSlide(scaffold.page, tokens)
    }
}
