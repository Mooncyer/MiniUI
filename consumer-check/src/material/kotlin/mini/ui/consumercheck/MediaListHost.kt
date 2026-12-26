package mini.ui.consumercheck

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import mini.ui.MiniMediaCard
import mini.ui.MiniTokens
import mini.ui.MiniUi

internal fun createMediaPreview(context: Context, ui: MiniUi, titles: List<String>, tokens: MiniTokens): View =
    RecyclerView(context).apply {
        layoutManager = LinearLayoutManager(context)
        isNestedScrollingEnabled = false
        adapter = MediaCardAdapter(ui, titles, tokens)
    }

private class MediaCardAdapter(
    private val ui: MiniUi,
    private val titles: List<String>,
    private val tokens: MiniTokens,
) : RecyclerView.Adapter<MediaCardAdapter.Holder>() {
    class Holder(val card: MiniMediaCard) : RecyclerView.ViewHolder(card)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ui.mediaCard().apply {
            layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.card.bind(titles[position], ColorDrawable(tokens.colors.accent)) {}
    }

    override fun onViewRecycled(holder: Holder) {
        holder.card.bind("", null, null)
    }

    override fun getItemCount(): Int = titles.size
}
