package mini.ui.sample

import android.app.Activity
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import mini.ui.CrownDispatcher
import mini.ui.CrownMode
import mini.ui.MiniAction
import mini.ui.MiniBackDispatcher
import mini.ui.MiniButtonStyle
import mini.ui.MiniConfirmStyle
import mini.ui.MiniDialogHost
import mini.ui.MiniDialogSwipe
import mini.ui.MiniHaptics
import mini.ui.MiniHomeExit
import mini.ui.MiniLayout
import mini.ui.MiniScrollState
import mini.ui.MiniStatus
import mini.ui.MiniSwipeBackCallbacks
import mini.ui.MiniSwipeBackLayout
import mini.ui.MiniThemeHelper
import mini.ui.MiniThemeMode
import mini.ui.MiniTokens
import mini.ui.MiniTransitions
import mini.ui.MiniUi
import mini.ui.MiniWindowBars
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private enum class Page {
        GALLERY,
        DIRECTORY,
        SETTINGS,
        SETTINGS_APPEARANCE,
        SETTINGS_CROWN,
        SETTINGS_LANGUAGE,
        SETTINGS_LIBRARY,
        ABOUT,
        COVER,
        NOTE,
    }

    private enum class Transition { NONE, PUSH, POP, FADE, FADE_PREV }

    private val positions = IntArray(Page.entries.size)
    private val preferences by lazy { getSharedPreferences("sample_ui", MODE_PRIVATE) }
    private var crown = CrownDispatcher(mode = CrownMode.STANDARD, pixelsPerUnit = 4f)
    private val dialogHost = MiniDialogHost { syncCrown() }
    private val backDispatcher by lazy {
        MiniBackDispatcher(
            activity = this,
            onBackInvoked = { back() },
        )
    }

    private lateinit var rootContainer: MiniSwipeBackLayout
    private var screen = Page.GALLERY
    private var settingsFrom = Page.GALLERY
    private var currentScroll: ScrollView? = null
    private var currentPageView: View? = null
    private var cachedGalleryView: View? = null
    private var cachedDirectoryView: View? = null
    private var cachedSettingsView: View? = null
    private var cachedDarkState = true
    private var cachedGradientState = false
    private var activeIndex = 0
    private var baseline = false
    private var themeMode = MiniThemeMode.DARK
    private var languageTag = "system"
    private var gradient = false
    private var fullscreenDialogs = false
    private var motionEnabled = true
    private var homeSwipePreview = true
    private var crownCustomEnabled = false
    private var crownMode = CrownMode.STANDARD
    private var crownSpeed = 4
    private var notesVisible = true
    private var previewName = ""

    private val isDark get() = MiniThemeHelper.resolveDark(themeMode, resources.configuration)
    private val light get() = !isDark
    private val tokens get() = if (isDark) MiniTokens.Dark else MiniTokens.Light

    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences("sample_ui", MODE_PRIVATE)
        val tag = prefs.getString("language", "system")
        super.attachBaseContext(MiniThemeHelper.wrapLocaleContext(newBase, tag))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        baseline = intent.getBooleanExtra("baseline", false)
        themeMode = when {
            savedInstanceState != null -> MiniThemeMode.fromPref(savedInstanceState.getString("theme_mode"), MiniThemeMode.DARK)
            intent.hasExtra("light") -> if (intent.getBooleanExtra("light", false)) MiniThemeMode.LIGHT else MiniThemeMode.DARK
            preferences.contains("theme_mode") -> MiniThemeMode.fromPref(preferences.getString("theme_mode", null), MiniThemeMode.DARK)
            preferences.getBoolean("light", false) -> MiniThemeMode.LIGHT
            else -> MiniThemeMode.DARK
        }
        languageTag = preferences.getString("language", "system") ?: "system"
        gradient = preferences.getBoolean("gradient", false)
        if (savedInstanceState != null) {
            gradient = savedInstanceState.getBoolean("gradient", gradient)
        }
        fullscreenDialogs = preferences.getBoolean("fullscreen_dialogs", false)
        motionEnabled = preferences.getBoolean("motion", true)
        homeSwipePreview = preferences.getBoolean("home_swipe_preview", true)
        // 默认优先平台 ScrollView 原生处理 ACTION_SCROLL；仅在显式开启时启用 CrownDispatcher。
        crownCustomEnabled = preferences.getBoolean("crown", false)
        crownMode = parseCrownMode(preferences.getString("crown_mode", null))
        crownSpeed = preferences.getInt("speed", 4).coerceIn(1, 8)
        crown = CrownDispatcher(mode = crownMode, pixelsPerUnit = crownSpeed.toFloat())
        notesVisible = preferences.getBoolean("notes", true)
        previewName = getString(R.string.dialog_preview_default)
        screen = savedInstanceState?.getString("screen")?.let(::parsePage) ?: when (intent.getStringExtra("page")) {
            "directory" -> Page.DIRECTORY
            "settings" -> Page.SETTINGS
            "settings_appearance" -> Page.SETTINGS_APPEARANCE
            "settings_crown" -> Page.SETTINGS_CROWN
            "settings_language" -> Page.SETTINGS_LANGUAGE
            "settings_library" -> Page.SETTINGS_LIBRARY
            "about" -> Page.ABOUT
            else -> Page.GALLERY
        }
        settingsFrom = savedInstanceState?.getString("settings_from")?.let(::parsePage) ?: Page.GALLERY
        activeIndex = savedInstanceState?.getInt("active")?.coerceIn(fixtures.indices) ?: 0
        savedInstanceState?.getIntArray("positions")?.takeIf { it.size == positions.size }?.copyInto(positions)

        rootContainer = MiniSwipeBackLayout(this, tokens).apply {
            setBackgroundColor(Color.TRANSPARENT)
            fullScreenSwipeEnabled = true
            hapticFeedbackEnabledOnCommit = true
            callbacks = object : MiniSwipeBackCallbacks {
                override fun canSwipeBack(): Boolean = screen != Page.GALLERY

                override fun resolveBackPreview(): View? = resolveParentPreview()

                override fun onSwipeBackCommitted(dragOffsetX: Float, previewView: View?) {
                    back(dragOffsetX = dragOffsetX)
                }

                override fun canSwipeToHome(): Boolean = screen == Page.GALLERY && homeSwipePreview

                override fun onSwipeToHomeCommitted(dragOffsetX: Float) {
                    MiniHomeExit.finishWithoutTransition(this@MainActivity, removeTask = true)
                }

                override fun canSwipeForward(): Boolean = screen == Page.GALLERY

                override fun resolveForwardPreview(): View? = resolveSettingsForwardPreview()

                override fun onSwipeForwardCommitted(dragOffsetX: Float, previewView: View?, outgoingView: View?) {
                    saveScroll()
                    settingsFrom = Page.GALLERY
                    screen = Page.SETTINGS
                    val reused = previewView?.takeIf { it === cachedSettingsView && cachedDarkState == isDark && cachedGradientState == gradient }
                    if (reused != null) {
                        val previous = outgoingView ?: rootContainer.findTopContentView(excluding = reused)
                        currentPageView = reused
                        currentScroll = findScrollView(reused)
                        if (motionEnabled && !this@MainActivity.baseline) {
                            MiniTransitions.pushHorizontal(rootContainer, previous, reused, tokens)
                        } else {
                            for (i in 0 until rootContainer.childCount) {
                                MiniTransitions.cancelAndReset(rootContainer.getChildAt(i))
                            }
                            rootContainer.removeAllViews()
                            rootContainer.addView(reused, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                        }
                        MiniWindowBars.updateAppearance(window, isDark = isDark)
                        backDispatcher.sync(true)
                        syncCrown()
                        currentScroll?.let { scroll ->
                            MiniScrollState.restore(scroll, positions[Page.SETTINGS.ordinal]) { currentScroll === scroll }
                        }
                    } else {
                        render(Transition.PUSH)
                    }
                }
            }
        }
        setContentView(rootContainer)
        render(Transition.NONE)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (themeMode == MiniThemeMode.SYSTEM) {
            rerender()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        saveScroll()
        outState.putString("screen", screen.name)
        outState.putString("settings_from", settingsFrom.name)
        outState.putInt("active", activeIndex)
        outState.putString("theme_mode", themeMode.prefValue)
        outState.putBoolean("gradient", gradient)
        outState.putIntArray("positions", positions.copyOf())
        super.onSaveInstanceState(outState)
    }

    override fun onStop() {
        if (::rootContainer.isInitialized) {
            rootContainer.cancelActiveDrag()
        }
        dropOffscreenPageCaches()
        super.onStop()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN || level >= TRIM_MEMORY_RUNNING_LOW) {
            dropOffscreenPageCaches()
        }
    }

    override fun onDestroy() {
        dialogHost.release()
        if (::rootContainer.isInitialized) {
            rootContainer.cancelActiveDrag()
            for (i in 0 until rootContainer.childCount) {
                MiniTransitions.cancelAndReset(rootContainer.getChildAt(i))
            }
        }
        cachedGalleryView = null
        cachedDirectoryView = null
        cachedSettingsView = null
        currentPageView = null
        currentScroll = null
        backDispatcher.unregister()
        crown.target = null
        super.onDestroy()
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
        (crownCustomEnabled && crown.dispatch(event)) || super.dispatchGenericMotionEvent(event)

    @Deprecated("Fallback for API < 33; API 33+ uses OnBackInvokedDispatcher.")
    override fun onBackPressed() {
        if (!backDispatcher.handleLegacyBack(screen != Page.GALLERY)) {
            MiniHomeExit.finishWithoutTransition(this, removeTask = true)
        }
    }

    private fun dropOffscreenPageCaches() {
        if (cachedGalleryView !== currentPageView) cachedGalleryView = null
        if (cachedDirectoryView !== currentPageView) cachedDirectoryView = null
        if (cachedSettingsView !== currentPageView) cachedSettingsView = null
    }

    private fun resolveSettingsForwardPreview(): View {
        val existing = cachedSettingsView
        if (existing != null && cachedDarkState == isDark && cachedGradientState == gradient && settingsFrom == Page.GALLERY && existing !== currentPageView) {
            return existing
        }
        val widgetContext = MiniThemeHelper.wrapWidgetContext(this, isDark)
        val ui = MiniUi(widgetContext, tokens)
        val root = ui.page().apply { id = R.id.sample_settings }
        val body = ui.column(tokens.dimensions.spaceXs).apply { setPaddingRelative(0, dp(4), 0, dp(4)) }
        val scroll = ContentScrollView().apply {
            id = R.id.sample_scroll
            isSaveEnabled = false
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(body, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        val header = ui.header(
            getString(R.string.settings),
            leadingAction = icon(ui, R.drawable.ic_back, R.string.back, action = { back() }),
        )
        root.addView(header, fullWidth())
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        buildSettingsHome(ui, body)
        cachedDarkState = isDark
        cachedGradientState = gradient
        cachedSettingsView = root
        return root
    }

    private fun findScrollView(view: View): ScrollView? {
        if (view is ScrollView) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                findScrollView(view.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    private fun resolveParentPreview(): View? {
        if (cachedDarkState != isDark || cachedGradientState != gradient) return null
        val target = when (screen) {
            Page.GALLERY -> null
            Page.DIRECTORY, Page.COVER -> cachedGalleryView
            Page.SETTINGS -> if (settingsFrom == Page.DIRECTORY) cachedDirectoryView else cachedGalleryView
            Page.SETTINGS_APPEARANCE, Page.SETTINGS_CROWN, Page.SETTINGS_LANGUAGE, Page.SETTINGS_LIBRARY, Page.ABOUT -> cachedSettingsView
            Page.NOTE -> cachedDirectoryView
        }
        return target?.takeIf { it !== currentPageView }
    }

    private fun parsePage(name: String): Page? = Page.entries.firstOrNull { it.name == name }

    private fun parseCrownMode(name: String?): CrownMode =
        CrownMode.entries.firstOrNull { it.name == name } ?: CrownMode.STANDARD

    private fun back(dragOffsetX: Float = 0f) = navigate(
        when (screen) {
            Page.GALLERY -> Page.GALLERY
            Page.DIRECTORY, Page.COVER -> Page.GALLERY
            Page.SETTINGS -> settingsFrom
            Page.SETTINGS_APPEARANCE, Page.SETTINGS_CROWN, Page.SETTINGS_LANGUAGE, Page.SETTINGS_LIBRARY, Page.ABOUT -> Page.SETTINGS
            Page.NOTE -> Page.DIRECTORY
        },
        transition = Transition.POP,
        dragOffsetX = dragOffsetX,
    )

    private fun saveScroll() {
        currentScroll?.let { positions[screen.ordinal] = it.scrollY }
    }

    private fun navigate(next: Page, transition: Transition = Transition.PUSH, dragOffsetX: Float = 0f) {
        saveScroll()
        if (next == Page.SETTINGS && !isSettingsPage(screen)) settingsFrom = screen
        screen = next
        render(transition, dragOffsetX)
    }

    private fun isSettingsPage(page: Page): Boolean = page == Page.SETTINGS ||
        page == Page.SETTINGS_APPEARANCE || page == Page.SETTINGS_CROWN ||
        page == Page.SETTINGS_LANGUAGE || page == Page.SETTINGS_LIBRARY || page == Page.ABOUT

    private fun rerender() {
        saveScroll()
        cachedGalleryView = null
        cachedDirectoryView = null
        cachedSettingsView = null
        render(Transition.NONE)
    }

    private fun syncCrown() {
        if (crown.mode != crownMode) {
            crown = CrownDispatcher(mode = crownMode, pixelsPerUnit = crownSpeed.toFloat())
        } else if (crown.pixelsPerUnit != crownSpeed.toFloat()) {
            crown.pixelsPerUnit = crownSpeed.toFloat()
        }
        crown.target = currentScroll.takeIf { crownCustomEnabled && !dialogHost.isShowing }
        if (crown.target == null) crown.reset()
    }

    private fun saveSettings() {
        preferences.edit()
            .putString("theme_mode", themeMode.prefValue)
            .putBoolean("light", light)
            .putString("language", languageTag)
            .putBoolean("gradient", gradient)
            .putBoolean("fullscreen_dialogs", fullscreenDialogs)
            .putBoolean("motion", motionEnabled)
            .putBoolean("home_swipe_preview", homeSwipePreview)
            .putBoolean("crown", crownCustomEnabled)
            .putString("crown_mode", crownMode.name)
            .putInt("speed", crownSpeed)
            .putBoolean("notes", notesVisible)
            .apply()
    }

    private fun initialContentWidthDp(): Float {
        val configuration = resources.configuration
        val d = tokens.dimensions
        val shortSideDp = minOf(configuration.screenWidthDp, configuration.screenHeightDp)
        val gutterDp = if (configuration.isScreenRound) {
            maxOf(d.pageMargin, (shortSideDp * (d.roundHorizontalPercent / 100f)).roundToInt())
        } else 0
        return (configuration.screenWidthDp - gutterDp * 2).coerceAtLeast(0).toFloat()
    }

    private fun render(transition: Transition, dragOffsetX: Float = 0f) {
        crown.target = null
        rootContainer.tokens = tokens
        rootContainer.cancelActiveDrag()
        MiniWindowBars.configure(window, isDark = isDark)
        // 保持根容器透明以便左滑根页面时露出底层真实桌面；各页面自身持有不透明底色。
        rootContainer.setBackgroundColor(Color.TRANSPARENT)

        val widgetContext = MiniThemeHelper.wrapWidgetContext(this, isDark)
        val ui = MiniUi(widgetContext, tokens)
        val root = ui.page().apply {
            id = when (screen) {
                Page.GALLERY -> R.id.sample_gallery
                Page.DIRECTORY -> R.id.sample_directory
                Page.SETTINGS -> R.id.sample_settings
                Page.SETTINGS_APPEARANCE -> R.id.sample_settings_appearance
                Page.SETTINGS_CROWN -> R.id.sample_settings_crown
                Page.SETTINGS_LANGUAGE -> R.id.sample_settings_language
                Page.SETTINGS_LIBRARY -> R.id.sample_settings_library
                Page.ABOUT -> R.id.sample_about
                Page.COVER -> R.id.sample_cover
                Page.NOTE -> R.id.sample_note
            }
        }
        val body = ui.column(tokens.dimensions.spaceXs).apply { setPaddingRelative(0, dp(4), 0, dp(4)) }
        val scroll = ContentScrollView().apply {
            id = R.id.sample_scroll
            isSaveEnabled = false
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(body, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        val initialWidthDp = initialContentWidthDp()
        val navigation = navigation(ui, scroll, body, initialWidthDp)
        root.addView(navigation, fullWidth())
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        when (screen) {
            Page.GALLERY -> buildGallery(ui, scroll, body, initialWidthDp)
            Page.DIRECTORY -> buildDirectory(ui, body)
            Page.SETTINGS -> buildSettingsHome(ui, body)
            Page.SETTINGS_APPEARANCE -> buildAppearanceSettings(ui, body)
            Page.SETTINGS_CROWN -> buildCrownSettings(ui, body)
            Page.SETTINGS_LANGUAGE -> buildLanguageSettings(ui, body)
            Page.SETTINGS_LIBRARY -> buildLibrarySettings(ui, body)
            Page.ABOUT -> buildAboutPage(ui, body)
            Page.COVER -> buildCover(ui, body)
            Page.NOTE -> buildNote(body)
        }
        cachedDarkState = isDark
        cachedGradientState = gradient
        when (screen) {
            Page.GALLERY -> cachedGalleryView = root
            Page.DIRECTORY -> cachedDirectoryView = root
            Page.SETTINGS -> cachedSettingsView = root
            else -> Unit
        }

        val previousView = currentPageView
        currentPageView = root
        currentScroll = scroll
        val effectiveTransition = if (motionEnabled && !baseline) transition else Transition.NONE
        when (effectiveTransition) {
            Transition.NONE -> {
                for (i in 0 until rootContainer.childCount) {
                    MiniTransitions.cancelAndReset(rootContainer.getChildAt(i))
                }
                rootContainer.removeAllViews()
                rootContainer.addView(root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            }
            Transition.PUSH -> {
                MiniTransitions.pushHorizontal(rootContainer, previousView, root, tokens)
            }
            Transition.POP -> {
                if (previousView != null) {
                    MiniTransitions.popHorizontal(rootContainer, previousView, root, dragOffsetX = dragOffsetX, tokens = tokens)
                } else {
                    rootContainer.removeAllViews()
                    rootContainer.addView(root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                }
            }
            Transition.FADE, Transition.FADE_PREV -> {
                for (i in 0 until rootContainer.childCount) {
                    MiniTransitions.cancelAndReset(rootContainer.getChildAt(i))
                }
                rootContainer.removeAllViews()
                rootContainer.addView(root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                MiniTransitions.enterFadeSlide(root, tokens, fromRight = effectiveTransition == Transition.FADE)
            }
        }
        MiniWindowBars.updateAppearance(window, isDark = isDark)
        backDispatcher.sync(screen != Page.GALLERY)
        syncCrown()
        MiniScrollState.restore(scroll, positions[screen.ordinal]) { currentScroll === scroll }
    }

    private fun navigation(ui: MiniUi, scroll: ContentScrollView, body: LinearLayout, initialWidthDp: Float): View {
        val title = getString(
            when (screen) {
                Page.GALLERY, Page.COVER -> R.string.gallery
                Page.DIRECTORY, Page.NOTE -> R.string.directory
                Page.SETTINGS -> R.string.settings
                Page.SETTINGS_APPEARANCE -> R.string.section_appearance
                Page.SETTINGS_CROWN -> R.string.section_crown
                Page.SETTINGS_LANGUAGE -> R.string.section_language
                Page.SETTINGS_LIBRARY -> R.string.section_library
                Page.ABOUT -> R.string.section_about
            },
        )
        if (screen != Page.GALLERY && screen != Page.DIRECTORY) {
            return ui.header(title, leadingAction = icon(ui, R.drawable.ic_back, R.string.back, action = { back() }))
        }
        val settings = icon(ui, R.drawable.ic_settings, R.string.settings, R.id.sample_settings_link) { navigate(Page.SETTINGS) }
        val links = LinearLayout(this).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL }
        val isGallery = screen == Page.GALLERY
        val peer = icon(
            ui,
            if (isGallery) R.drawable.ic_notes else R.drawable.ic_gallery,
            if (isGallery) R.string.directory else R.string.gallery,
            R.id.sample_peer_link,
        ) {
            navigate(if (isGallery) Page.DIRECTORY else Page.GALLERY, if (isGallery) Transition.PUSH else Transition.POP)
        }
        links.addView(peer)
        links.addView(settings)
        val peerBelow = ui.button(getString(if (isGallery) R.string.directory else R.string.gallery), MiniButtonStyle.SECONDARY) {
            navigate(if (isGallery) Page.DIRECTORY else Page.GALLERY, if (isGallery) Transition.PUSH else Transition.POP)
        }.apply { visibility = View.GONE }
        body.addView(peerBelow, fullWidth())
        fun applyNavigationWidth(widthDp: Float) {
            val configuration = resources.configuration
            val inline = !configuration.isScreenRound && widthDp >= INLINE_NAV_MIN_WIDTH_DP &&
                configuration.fontScale <= MiniLayout.MAX_TWO_COLUMN_FONT_SCALE
            peer.visibility = if (inline) View.VISIBLE else View.GONE
            peerBelow.visibility = if (inline) View.GONE else View.VISIBLE
        }
        applyNavigationWidth(initialWidthDp)
        scroll.onContentWidth = ::applyNavigationWidth
        return ui.header(
            title,
            action = links,
            onTitleClick = if (isGallery) {
                { MiniHomeExit.finishWithoutTransition(this, removeTask = true) }
            } else null,
        )
    }

    private fun buildGallery(ui: MiniUi, scroll: ContentScrollView, body: LinearLayout, initialWidthDp: Float) {
        val grid = ui.column(0)
        body.addView(grid, fullWidth())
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
                    row.addView(
                        cells.getOrNull(end) ?: View(this),
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                            if (column > 0) marginStart = gap
                        },
                    )
                }
                grid.addView(row, fullWidth().apply { if (start != 0) topMargin = gap })
            }
            currentColumns = columns
        }
        val initialConfig = resources.configuration
        arrange(MiniLayout.columns(initialWidthDp, initialConfig.fontScale, initialConfig.isScreenRound))
        val navigationWidth = scroll.onContentWidth
        scroll.onContentWidth = { width ->
            navigationWidth?.invoke(width)
            val configuration = resources.configuration
            arrange(MiniLayout.columns(width, configuration.fontScale, configuration.isScreenRound))
        }
    }

    private fun buildDirectory(ui: MiniUi, body: LinearLayout) {
        if (!notesVisible) {
            val restore = ui.button(getString(R.string.restore_notes), useGradient = gradient && isDark) {
                notesVisible = true
                saveSettings()
                rerender()
            }
            body.addView(ui.status(MiniStatus.EMPTY, getString(R.string.no_notes), action = restore), fullWidth())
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
            body.addView(if (baseline) nativeRow(this, tokens, title, subtitle, click) else ui.row(title, subtitle, onClick = click), fullWidth())
        }
    }

    private fun buildSettingsHome(ui: MiniUi, body: LinearLayout) {
        val themeSummary = getString(
            when (themeMode) {
                MiniThemeMode.DARK -> R.string.theme_dark
                MiniThemeMode.LIGHT -> R.string.theme_light
                MiniThemeMode.SYSTEM -> R.string.theme_system
            },
        )
        val crownSummary = if (!crownCustomEnabled) {
            getString(R.string.crown_summary_native)
        } else {
            val modeShort = getString(
                when (crownMode) {
                    CrownMode.STANDARD -> R.string.crown_mode_standard_short
                    CrownMode.VERTICAL_WHEEL -> R.string.crown_mode_wheel_short
                    CrownMode.ROTARY_ENCODER -> R.string.crown_mode_rotary_short
                },
            )
            getString(R.string.crown_summary_custom, modeShort, crownSpeed)
        }
        val langSummary = when (languageTag) {
            "zh" -> getString(R.string.lang_zh)
            "en" -> getString(R.string.lang_en)
            else -> getString(R.string.lang_system)
        }
        val librarySummary = getString(if (notesVisible) R.string.library_summary_ready else R.string.library_summary_empty)
        val versionSummary = versionLabel()

        body.addView(entryRow(ui, R.string.section_appearance, themeSummary) { navigate(Page.SETTINGS_APPEARANCE) }, fullWidth())
        body.addView(entryRow(ui, R.string.section_crown, crownSummary) { navigate(Page.SETTINGS_CROWN) }, fullWidth())
        body.addView(entryRow(ui, R.string.section_language, langSummary) { navigate(Page.SETTINGS_LANGUAGE) }, fullWidth())
        body.addView(entryRow(ui, R.string.section_library, librarySummary) { navigate(Page.SETTINGS_LIBRARY) }, fullWidth())
        body.addView(entryRow(ui, R.string.section_about, versionSummary) { navigate(Page.ABOUT) }, fullWidth())
        body.addView(
            ui.button(getString(R.string.restore_defaults), MiniButtonStyle.DANGER) {
                showConfirmation(ui, R.string.restore_defaults, R.string.restore_defaults_message, R.string.restore, destructive = true) {
                    themeMode = MiniThemeMode.DARK
                    languageTag = "system"
                    gradient = false
                    fullscreenDialogs = false
                    motionEnabled = true
                    homeSwipePreview = true
                    crownCustomEnabled = false
                    crownMode = CrownMode.STANDARD
                    crownSpeed = 4
                    saveSettings()
                    recreate()
                }
            }.apply { id = R.id.sample_reset },
            fullWidth(),
        )
    }

    private fun buildAppearanceSettings(ui: MiniUi, body: LinearLayout) {
        val modes = listOf(MiniThemeMode.DARK, MiniThemeMode.LIGHT, MiniThemeMode.SYSTEM)
        body.addView(
            ui.radioGroup(
                listOf(getString(R.string.theme_dark), getString(R.string.theme_light), getString(R.string.theme_system)),
                modes.indexOf(themeMode).coerceAtLeast(0),
            ) { idx ->
                val next = modes[idx]
                if (next != themeMode) {
                    themeMode = next
                    saveSettings()
                    rerender()
                }
            },
            fullWidth(),
        )
        val gradientSwitch = ui.motionSwitchRow(getString(R.string.gradient_buttons), gradient && isDark) {
            gradient = it
            saveSettings()
            rerender()
        }
        gradientSwitch.isEnabled = isDark
        body.addView(gradientSwitch, fullWidth())
        if (!isDark) {
            body.addView(
                text(getString(R.string.gradient_buttons_dark_only), tokens.dimensions.captionSp, color = tokens.colors.muted).apply {
                    setPaddingRelative(dp(tokens.dimensions.spaceMd), 0, dp(tokens.dimensions.spaceMd), 0)
                },
                fullWidth(),
            )
        }
        body.addView(
            ui.motionSwitchRow(getString(R.string.fullscreen_dialogs), fullscreenDialogs) {
                fullscreenDialogs = it
                saveSettings()
            },
            fullWidth(),
        )
        body.addView(
            ui.motionSwitchRow(getString(R.string.motion_enabled), motionEnabled) {
                motionEnabled = it
                saveSettings()
            },
            fullWidth(),
        )
        body.addView(
            ui.motionSwitchRow(getString(R.string.home_swipe_preview), homeSwipePreview) {
                homeSwipePreview = it
                saveSettings()
            },
            fullWidth(),
        )
    }

    private fun buildCrownSettings(ui: MiniUi, body: LinearLayout) {
        val modes = listOf(CrownMode.STANDARD, CrownMode.VERTICAL_WHEEL, CrownMode.ROTARY_ENCODER)
        val modeGroup = ui.radioGroup(
            listOf(
                getString(R.string.crown_mode_standard),
                getString(R.string.crown_mode_wheel),
                getString(R.string.crown_mode_rotary),
            ),
            modes.indexOf(crownMode).coerceAtLeast(0),
        ) { idx ->
            crownMode = modes[idx]
            saveSettings()
            syncCrown()
        }.apply { isEnabled = crownCustomEnabled }
        val speedRow = ui.seekRow(
            getString(R.string.crown_speed),
            1..8,
            crownSpeed,
            { getString(R.string.crown_speed_value, it) },
        ) {
            crownSpeed = it
            saveSettings()
            syncCrown()
        }.apply { isEnabled = crownCustomEnabled }
        body.addView(
            ui.motionSwitchRow(getString(R.string.crown_enabled), crownCustomEnabled) {
                crownCustomEnabled = it
                modeGroup.isEnabled = it
                speedRow.isEnabled = it
                saveSettings()
                syncCrown()
            },
            fullWidth(),
        )
        body.addView(modeGroup, fullWidth())
        body.addView(speedRow, fullWidth())
    }

    private fun buildLanguageSettings(ui: MiniUi, body: LinearLayout) {
        val options = listOf("system", "zh", "en")
        body.addView(
            ui.radioGroup(
                listOf(getString(R.string.lang_system), getString(R.string.lang_zh), getString(R.string.lang_en)),
                options.indexOf(languageTag).coerceAtLeast(0),
            ) { idx ->
                val next = options[idx]
                if (next != languageTag) {
                    languageTag = next
                    saveSettings()
                    recreate()
                }
            },
            fullWidth(),
        )
    }

    private fun buildLibrarySettings(ui: MiniUi, body: LinearLayout) {
        body.addView(
            ui.button(getString(R.string.dialog_preview), MiniButtonStyle.SECONDARY) {
                showInputDialogPreview(ui)
            },
            fullWidth(),
        )
        if (notesVisible) {
            body.addView(
                ui.button(getString(R.string.clear_notes), MiniButtonStyle.DANGER) {
                    showConfirmation(ui, R.string.clear_notes, R.string.clear_notes_message, R.string.clear, destructive = true) {
                        notesVisible = false
                        positions[Page.DIRECTORY.ordinal] = 0
                        saveSettings()
                        rerender()
                    }
                },
                fullWidth(),
            )
        } else {
            body.addView(
                ui.button(getString(R.string.restore_notes), useGradient = gradient && isDark) {
                    notesVisible = true
                    saveSettings()
                    rerender()
                },
                fullWidth(),
            )
        }
    }

    private fun buildAboutPage(ui: MiniUi, body: LinearLayout) {
        val info = packageInfo()
        val versionName = info.versionName.orEmpty()
        val versionCode = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        body.addView(infoCard(ui, listOf(
            getString(R.string.app_name),
            getString(R.string.about_version, versionName, versionCode),
            getString(R.string.about_framework, versionName),
            getString(R.string.about_package, packageName),
            getString(R.string.about_license),
            getString(R.string.about_privacy),
        )), fullWidth())
        body.addView(
            ui.button(getString(R.string.check_updates), useGradient = gradient && isDark) {
                openReleasesPage(ui)
            },
            fullWidth(),
        )
    }

    private fun openReleasesPage(ui: MiniUi) {
        val url = getString(R.string.updates_url)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            showNoBrowserDialog(ui, url)
        } catch (_: SecurityException) {
            showNoBrowserDialog(ui, url)
        }
    }

    private fun showNoBrowserDialog(ui: MiniUi, url: String) {
        val dialog = ui.dialog(
            title = getString(R.string.check_updates),
            message = getString(R.string.updates_no_handler, url),
            actions = listOf(
                MiniAction(getString(R.string.copy_address), MiniButtonStyle.PRIMARY) {
                    val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.check_updates), url))
                    Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show()
                },
                MiniAction(getString(R.string.close), MiniButtonStyle.SECONDARY) {},
            ),
            style = currentDialogStyle(),
        )
        MiniDialogSwipe.attach(dialog, tokens)
        dialogHost.show(dialog)
    }

    private fun entryRow(ui: MiniUi, titleRes: Int, summary: CharSequence, onClick: () -> Unit): View {
        val chevron = ImageView(ui.context).apply {
            val size = dp(18)
            layoutParams = LinearLayout.LayoutParams(size, size)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(R.drawable.ic_forward)
            imageTintList = android.content.res.ColorStateList.valueOf(tokens.colors.muted)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        return ui.itemRow(
            title = getString(titleRes),
            subtitle = summary,
            trailing = chevron,
            onClick = {
                MiniHaptics.tap(chevron)
                onClick()
            },
        )
    }

    private fun infoCard(ui: MiniUi, lines: List<String>): View {
        val d = tokens.dimensions
        val c = tokens.colors
        val pad = dp(d.spaceMd)
        val col = ui.column(d.spaceXs).apply {
            setPadding(pad, pad, pad, pad)
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(d.radius).toFloat()
                setColor(c.surface)
            }
        }
        lines.forEachIndexed { index, line ->
            col.addView(
                text(
                    line,
                    if (index == 0) d.bodySp else d.captionSp,
                    bold = index == 0,
                    color = if (index == 0) c.onSurface else c.muted,
                ),
                fullWidth(),
            )
        }
        return col
    }

    private fun currentDialogStyle(): MiniConfirmStyle =
        if (fullscreenDialogs) MiniConfirmStyle.FULLSCREEN else MiniConfirmStyle.CARD

    private fun showInputDialogPreview(ui: MiniUi) {
        val input = ui.textField(initialText = previewName, hint = getString(R.string.dialog_preview_hint))
        val errorText = TextView(ui.context).apply {
            textSize = tokens.dimensions.captionSp.toFloat()
            setTextColor(tokens.colors.danger)
            visibility = View.GONE
        }
        val content = ui.column(tokens.dimensions.spaceXs).apply {
            addView(input, fullWidth())
            addView(errorText, fullWidth())
        }
        val dialog = ui.dialog(
            title = getString(R.string.dialog_preview),
            content = content,
            actions = listOf(
                MiniAction(getString(R.string.dialog_preview_save), MiniButtonStyle.PRIMARY, dismissOnClick = false) {
                    val trimmed = input.text.toString().trim()
                    if (trimmed.isEmpty()) {
                        errorText.text = getString(R.string.dialog_preview_empty)
                        errorText.visibility = View.VISIBLE
                    } else {
                        previewName = trimmed
                        dialogHost.dismiss()
                    }
                },
                MiniAction(getString(R.string.cancel), MiniButtonStyle.SECONDARY) {},
            ),
            style = currentDialogStyle(),
        )
        MiniDialogSwipe.attach(dialog, tokens)
        dialogHost.show(dialog)
    }

    private fun showConfirmation(
        ui: MiniUi,
        title: Int,
        message: Int,
        action: Int,
        destructive: Boolean = false,
        confirm: () -> Unit,
    ) {
        val dialog = ui.confirm(
            getString(title),
            getString(message),
            getString(action),
            getString(R.string.cancel),
            destructive,
            currentDialogStyle(),
            confirm,
        )
        MiniDialogSwipe.attach(dialog, tokens)
        dialogHost.show(dialog)
    }

    private fun buildCover(ui: MiniUi, body: LinearLayout) {
        val fixture = fixtures[activeIndex]
        body.addView(ui.mediaCard().apply { bind(getString(fixture.album), coverArt(fixture.art)) }, fullWidth())
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val previous = icon(ui, R.drawable.ic_back, R.string.previous_album) { moveAlbum(-1) }
        val next = icon(ui, R.drawable.ic_forward, R.string.next_album) { moveAlbum(1) }
        previous.isEnabled = activeIndex > 0
        next.isEnabled = activeIndex < fixtures.lastIndex
        controls.addView(previous)
        controls.addView(
            text(
                getString(R.string.album_counter, activeIndex + 1, fixtures.size),
                tokens.dimensions.captionSp,
                color = tokens.colors.muted,
            ).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(0, -2, 1f),
        )
        controls.addView(next)
        body.addView(controls, fullWidth())
    }

    private fun moveAlbum(delta: Int) {
        activeIndex = (activeIndex + delta).coerceIn(fixtures.indices)
        positions[Page.COVER.ordinal] = 0
        render(if (delta < 0) Transition.FADE_PREV else Transition.FADE)
    }

    private fun buildNote(body: LinearLayout) {
        val fixture = fixtures[activeIndex]
        body.addView(text(getString(fixture.note), tokens.dimensions.titleSp, bold = true), fullWidth())
        body.addView(text(getString(fixture.body), tokens.dimensions.bodySp).apply { setLineSpacing(dp(4).toFloat(), 1f) }, fullWidth())
    }

    private fun packageInfo() = @Suppress("DEPRECATION") packageManager.getPackageInfo(packageName, 0)

    private fun versionLabel(): String {
        val info = packageInfo()
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        return getString(R.string.about_version, info.versionName.orEmpty(), code)
    }

    private fun icon(ui: MiniUi, drawable: Int, label: Int, viewId: Int = View.NO_ID, action: () -> Unit) =
        ui.iconButton(requireNotNull(getDrawable(drawable)), getString(label), action).apply { id = viewId }

    private fun fullWidth() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

    private fun text(value: CharSequence, size: Int, bold: Boolean = false, color: Int = tokens.colors.onBackground) = TextView(this).apply {
        this.text = value
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private inner class ContentScrollView : ScrollView(this@MainActivity) {
        var onContentWidth: ((Float) -> Unit)? = null
        private var lastWidth = -1

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            if (w > 0 && lastWidth != w) {
                lastWidth = w
                val widthDp = (w / resources.displayMetrics.density).roundToInt().toFloat()
                // 延迟到尺寸变化完成后再增删子视图，避免在测量/布局阶段触发重排。
                post {
                    if (isAttachedToWindow && currentScroll === this) {
                        onContentWidth?.invoke(widthDp)
                    }
                }
            }
        }
    }

    private companion object {
        const val INLINE_NAV_MIN_WIDTH_DP = 166f
    }
}
