package mini.ui.sample

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import mini.ui.CrownDispatcher
import mini.ui.CrownMode
import mini.ui.MiniButtonStyle
import mini.ui.MiniLayout
import mini.ui.MiniStatus
import mini.ui.MiniTokens
import mini.ui.MiniUi
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private enum class Page { GALLERY, DIRECTORY, SETTINGS, COVER, NOTE }

    private val positions = IntArray(Page.entries.size)
    private val preferences by lazy { getSharedPreferences("sample_ui", MODE_PRIVATE) }
    private val crown = CrownDispatcher(mode = CrownMode.OPPO, pixelsPerUnit = 4f)
    private var screen = Page.GALLERY
    private var settingsFrom = Page.GALLERY
    private var currentScroll: ScrollView? = null
    private var activeIndex = 0
    private var baseline = false
    private var light = false
    private var gradient = false
    private var crownEnabled = true
    private var crownSpeed = 4
    private var notesVisible = true
    private val tokens get() = if (light) MiniTokens.Light else MiniTokens.Dark

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        baseline = intent.getBooleanExtra("baseline", false)
        light = intent.getBooleanExtra("light", preferences.getBoolean("light", false))
        gradient = intent.getBooleanExtra("gradient", preferences.getBoolean("gradient", false))
        if (savedInstanceState != null) {
            light = savedInstanceState.getBoolean("light", light)
            gradient = savedInstanceState.getBoolean("gradient", gradient)
        }
        crownEnabled = preferences.getBoolean("crown", true)
        crownSpeed = preferences.getInt("speed", 4).coerceIn(1, 8)
        notesVisible = preferences.getBoolean("notes", true)
        screen = savedInstanceState?.getString("screen")?.let(Page::valueOf) ?: when (intent.getStringExtra("page")) {
            "directory" -> Page.DIRECTORY
            "settings" -> Page.SETTINGS
            else -> Page.GALLERY
        }
        settingsFrom = savedInstanceState?.getString("settings_from")?.let(Page::valueOf) ?: Page.GALLERY
        activeIndex = savedInstanceState?.getInt("active")?.coerceIn(fixtures.indices) ?: 0
        savedInstanceState?.getIntArray("positions")?.takeIf { it.size == positions.size }?.copyInto(positions)
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        saveScroll()
        outState.putString("screen", screen.name)
        outState.putString("settings_from", settingsFrom.name)
        outState.putInt("active", activeIndex)
        outState.putBoolean("light", light)
        outState.putBoolean("gradient", gradient)
        outState.putIntArray("positions", positions.copyOf())
        super.onSaveInstanceState(outState)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
        crown.dispatch(event) || super.dispatchGenericMotionEvent(event)

    @Deprecated("The sample opts out of predictive back; the Activity owns its demo navigation.")
    override fun onBackPressed() {
        if (screen == Page.GALLERY) finish() else back()
    }

    private fun back() = navigate(when (screen) {
        Page.GALLERY -> Page.GALLERY
        Page.DIRECTORY, Page.COVER -> Page.GALLERY
        Page.SETTINGS -> settingsFrom
        Page.NOTE -> Page.DIRECTORY
    })

    private fun saveScroll() {
        currentScroll?.let { positions[screen.ordinal] = it.scrollY }
    }

    private fun navigate(next: Page) {
        saveScroll()
        if (next == Page.SETTINGS && screen != Page.SETTINGS) settingsFrom = screen
        screen = next
        render()
    }

    private fun rerender() {
        saveScroll()
        render()
    }

    private fun syncCrown() {
        if (crown.pixelsPerUnit != crownSpeed.toFloat()) crown.pixelsPerUnit = crownSpeed.toFloat()
        crown.target = currentScroll.takeIf { crownEnabled }
    }

    private fun saveSettings() {
        preferences.edit().putBoolean("light", light).putBoolean("gradient", gradient)
            .putBoolean("crown", crownEnabled).putInt("speed", crownSpeed)
            .putBoolean("notes", notesVisible).apply()
    }

    private fun render() {
        crown.target = null
        setSystemBars()
        val ui = MiniUi(this, tokens)
        val root = ui.page().apply {
            id = when (screen) {
                Page.GALLERY -> R.id.sample_gallery
                Page.DIRECTORY -> R.id.sample_directory
                Page.SETTINGS -> R.id.sample_settings
                Page.COVER -> R.id.sample_cover
                Page.NOTE -> View.NO_ID
            }
        }
        val scroll = ContentScrollView().apply {
            id = R.id.sample_scroll
            isSaveEnabled = false
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val body = column().apply { setPaddingRelative(0, dp(4), 0, dp(4)) }
        scroll.addView(body, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        val navigation = navigation(ui, scroll, body)
        root.addView(navigation, fullWidth())
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        when (screen) {
            Page.GALLERY -> buildGallery(ui, scroll, body)
            Page.DIRECTORY -> buildDirectory(ui, body)
            Page.SETTINGS -> buildSettings(ui, body)
            Page.COVER -> buildCover(ui, body)
            Page.NOTE -> buildNote(body)
        }
        currentScroll = scroll
        setContentView(root)
        syncCrown()
        val previousY = positions[screen.ordinal]
        if (previousY != 0) {
            val observer = scroll.viewTreeObserver
            observer.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    scroll.viewTreeObserver.removeOnPreDrawListener(this)
                    if (currentScroll === scroll) scroll.scrollTo(0, previousY)
                    return true
                }
            })
        }
    }

    private fun navigation(ui: MiniUi, scroll: ContentScrollView, body: LinearLayout): View {
        val title = getString(when (screen) {
            Page.GALLERY, Page.COVER -> R.string.gallery
            Page.DIRECTORY, Page.NOTE -> R.string.directory
            Page.SETTINGS -> R.string.settings
        })
        if (screen == Page.SETTINGS || screen == Page.COVER || screen == Page.NOTE) {
            return ui.header(title, leadingAction = icon(ui, R.drawable.ic_back, R.string.back, action = ::back))
        }
        val settings = icon(ui, R.drawable.ic_settings, R.string.settings, R.id.sample_settings_link) { navigate(Page.SETTINGS) }
        val links = LinearLayout(this).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL }
        val isGallery = screen == Page.GALLERY
        val peer = icon(ui, if (isGallery) R.drawable.ic_notes else R.drawable.ic_gallery,
            if (isGallery) R.string.directory else R.string.gallery, R.id.sample_gallery_link) {
            navigate(if (isGallery) Page.DIRECTORY else Page.GALLERY)
        }
        links.addView(peer, squareTouchTarget())
        links.addView(settings, squareTouchTarget())
        val peerBelow = ui.button(getString(if (isGallery) R.string.directory else R.string.gallery), MiniButtonStyle.SECONDARY) {
            navigate(if (isGallery) Page.DIRECTORY else Page.GALLERY)
        }.apply { visibility = View.GONE }
        append(body, peerBelow, gap = false)
        fun applyNavigationWidth(widthDp: Float) {
            val configuration = resources.configuration
            val inline = !configuration.isScreenRound && widthDp >= 166f && configuration.fontScale <= 1.3f
            peer.visibility = if (inline) View.VISIBLE else View.GONE
            peerBelow.visibility = if (inline) View.GONE else View.VISIBLE
        }
        applyNavigationWidth((resources.configuration.screenWidthDp - tokens.dimensions.pageMargin * 2).toFloat())
        scroll.onContentWidth = ::applyNavigationWidth
        return ui.header(title, action = links)
    }

    private fun buildGallery(ui: MiniUi, scroll: ContentScrollView, body: LinearLayout) {
        val grid = column()
        append(body, grid, gap = false)
        val cells = fixtures.mapIndexed { index, fixture ->
            val title = getString(fixture.album)
            val art = coverArt(fixture.art)
            val click = {
                activeIndex = index
                positions[Page.COVER.ordinal] = 0
                navigate(Page.COVER)
            }
            if (baseline) nativeMediaCard(this, tokens, title, art, click) else ui.mediaCard().apply { bind(title, art, click) }
        }
        var currentColumns = 0
        fun arrange(columns: Int) {
            if (currentColumns == columns) return
            for (cell in cells) (cell.parent as? ViewGroup)?.removeView(cell)
            grid.removeAllViews()
            val gap = dp(tokens.dimensions.mediaGap)
            for (start in cells.indices step columns) {
                val row = LinearLayout(this)
                for (column in 0 until columns) {
                    val end = start + column
                    row.addView(cells.getOrNull(end) ?: View(this), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        if (column > 0) marginStart = gap
                    })
                }
                grid.addView(row, fullWidth().apply { if (start != 0) topMargin = gap })
            }
            currentColumns = columns
        }
        val navigationWidth = scroll.onContentWidth
        scroll.onContentWidth = { width ->
            navigationWidth?.invoke(width)
            val configuration = resources.configuration
            arrange(MiniLayout.columns(width, configuration.fontScale, configuration.isScreenRound))
        }
    }

    private fun buildDirectory(ui: MiniUi, body: LinearLayout) {
        if (!notesVisible) {
            val restore = ui.button(getString(R.string.restore_notes), useGradient = gradient && !light) {
                notesVisible = true
                saveSettings()
                rerender()
            }
            append(body, ui.status(MiniStatus.EMPTY, getString(R.string.no_notes), action = restore), gap = false)
            return
        }
        fixtures.forEachIndexed { index, fixture ->
            val title = getString(fixture.note)
            val date = getString(R.string.note_date, fixture.day)
            val subtitle = getString(R.string.note_meta, getString(R.string.note_format), date)
            val click = {
                activeIndex = index
                positions[Page.NOTE.ordinal] = 0
                navigate(Page.NOTE)
            }
            append(body, if (baseline) nativeRow(this, tokens, title, subtitle, click) else ui.row(title, subtitle, onClick = click))
        }
    }

    private fun buildSettings(ui: MiniUi, body: LinearLayout) {
        section(body, R.string.section_appearance, first = true)
        append(body, ui.radioGroup(listOf(getString(R.string.theme_dark), getString(R.string.theme_light)), if (light) 1 else 0) {
            val next = it == 1
            if (next != light) {
                light = next
                saveSettings()
                rerender()
            }
        })
        val gradientSwitch = ui.switchRow(getString(R.string.gradient_buttons), gradient && !light) {
            gradient = it
            saveSettings()
            rerender()
        }
        gradientSwitch.isEnabled = !light
        append(body, gradientSwitch)
        section(body, R.string.section_crown)
        append(body, ui.switchRow(getString(R.string.crown_enabled), crownEnabled) {
            crownEnabled = it
            saveSettings()
            syncCrown()
        })
        append(body, ui.seekRow(getString(R.string.crown_speed), 1..8, crownSpeed, { getString(R.string.crown_speed_value, it) }) {
            crownSpeed = it
            saveSettings()
            syncCrown()
        })
        section(body, R.string.section_library)
        append(body, ui.button(getString(R.string.restore_defaults), useGradient = gradient && !light) {
            showConfirmation(ui, R.string.restore_defaults, R.string.restore_defaults_message, R.string.restore) {
                light = false
                gradient = false
                crownEnabled = true
                crownSpeed = 4
                saveSettings()
                rerender()
            }
        }.apply { id = R.id.sample_reset })
        if (notesVisible) {
            append(body, ui.button(getString(R.string.clear_notes), MiniButtonStyle.DANGER) {
                showConfirmation(ui, R.string.clear_notes, R.string.clear_notes_message, R.string.clear, destructive = true) {
                    notesVisible = false
                    positions[Page.DIRECTORY.ordinal] = 0
                    saveSettings()
                    rerender()
                }
            })
        } else {
            append(body, ui.button(getString(R.string.restore_notes), MiniButtonStyle.SECONDARY) {
                notesVisible = true
                saveSettings()
                rerender()
            })
        }
    }

    private fun showConfirmation(ui: MiniUi, title: Int, message: Int, action: Int,
        destructive: Boolean = false, confirm: () -> Unit) {
        val dialog = ui.confirm(getString(title), getString(message), getString(action), getString(R.string.cancel), destructive, confirm)
        crown.target = null
        dialog.setOnDismissListener { syncCrown() }
        dialog.show()
    }

    private fun buildCover(ui: MiniUi, body: LinearLayout) {
        val fixture = fixtures[activeIndex]
        append(body, ui.mediaCard().apply { bind(getString(fixture.album), coverArt(fixture.art)) }, gap = false)
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val previous = icon(ui, R.drawable.ic_back, R.string.previous_album) { moveAlbum(-1) }
        val next = icon(ui, R.drawable.ic_forward, R.string.next_album) { moveAlbum(1) }
        previous.isEnabled = activeIndex > 0
        next.isEnabled = activeIndex < fixtures.lastIndex
        controls.addView(previous, squareTouchTarget())
        controls.addView(text(getString(R.string.album_counter, activeIndex + 1, fixtures.size), tokens.dimensions.captionSp,
            color = tokens.colors.muted).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(next, squareTouchTarget())
        append(body, controls)
    }

    private fun moveAlbum(delta: Int) {
        activeIndex = (activeIndex + delta).coerceIn(fixtures.indices)
        positions[Page.COVER.ordinal] = 0
        render()
    }

    private fun buildNote(body: LinearLayout) {
        val fixture = fixtures[activeIndex]
        append(body, text(getString(fixture.note), tokens.dimensions.titleSp, bold = true), gap = false)
        append(body, text(getString(fixture.body), tokens.dimensions.bodySp).apply { setLineSpacing(dp(4).toFloat(), 1f) })
    }

    private fun icon(ui: MiniUi, drawable: Int, label: Int, viewId: Int = View.NO_ID, action: () -> Unit) =
        ui.iconButton(requireNotNull(getDrawable(drawable)), getString(label), action).apply {
            id = viewId
            if (Build.VERSION.SDK_INT >= 26) tooltipText = getString(label)
        }

    private fun squareTouchTarget(): LinearLayout.LayoutParams {
        val size = dp(tokens.dimensions.touchMin)
        return LinearLayout.LayoutParams(size, size)
    }

    private fun fullWidth() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

    private fun append(parent: LinearLayout, child: View, gap: Boolean = true) =
        parent.addView(child, fullWidth().apply { if (gap) topMargin = dp(tokens.dimensions.spaceXs) })

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

    private fun section(parent: LinearLayout, string: Int, first: Boolean = false) {
        val label = text(getString(string), tokens.dimensions.captionSp, bold = true, color = tokens.colors.muted)
        if (Build.VERSION.SDK_INT >= 28) label.isAccessibilityHeading = true
        parent.addView(label, fullWidth().apply { if (!first) topMargin = dp(tokens.dimensions.spaceMd) })
    }

    private fun text(value: CharSequence, size: Int, bold: Boolean = false, color: Int = tokens.colors.onBackground) = TextView(this).apply {
        this.text = value
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private inner class ContentScrollView : ScrollView(this@MainActivity) {
        var onContentWidth: ((Float) -> Unit)? = null
        private var lastWidth = -1

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val available = View.MeasureSpec.getSize(widthMeasureSpec)
            if (lastWidth != available) {
                lastWidth = available
                val widthDp = (available / resources.displayMetrics.density).roundToInt().toFloat()
                onContentWidth?.invoke(widthDp)
            }
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }

    @Suppress("DEPRECATION")
    private fun setSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        if (light) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        if (light && Build.VERSION.SDK_INT >= 26) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        window.decorView.systemUiVisibility = flags
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
    }
}
