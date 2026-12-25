package mini.ui.consumercheck

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import mini.ui.MiniTokens
import mini.ui.MiniUi

internal fun createMediaPreview(context: Context, ui: MiniUi, titles: List<String>, tokens: MiniTokens): View =
    LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        titles.forEach { title ->
            addView(
                ui.mediaCard().apply { bind(title, ColorDrawable(tokens.colors.accent)) {} },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
            )
        }
    }
