package mini.ui.sample

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
        GALLERY, DIRECTORY, SETTINGS, SETTINGS_APPEARANCE, SETTINGS_CROWN,
        SETTINGS_LANGUAGE, SETTINGS_LIBRARY, ABOUT, COVER, NOTE,
    }

    private enum class Transition { NONE, PUSH, POP, FADE, FADE_PREV }

    private val positions = IntArray(Page.entries.size)
    private lateinit var preferences: android.content.SharedPreferences
    private var crown = CrownDispatcher(mode = CrownMode.STANDARD, pixelsPerUnit = 4f)
    private val dialogHost = MiniDialogHost { syncCrown() }
    private lateinit var backDispatcher: MiniBackDispatcher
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
    private val tokens get() = if (isDark) MiniTokens.Dark else MiniTokens.Light

    override fun attachBaseContext(newBase: Context) {
        val tag = newBase.getSharedPreferences("sample_ui", MODE_PRIVATE).getString("language", "system")
        super.attachBaseContext(MiniThemeHelper.wrapLocaleContext(newBase, tag))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = getSharedPreferences("sample_ui", MODE_PRIVATE)
        backDispatcher = MiniBackDispatcher(this, onBackInvoked = { back() })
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
        if (savedInstanceState != null) gradient = savedInstanceState.getBoolean("gradient", gradient)
        fullscreenDialogs = preferences.getBoolean("fullscreen_dialogs", false)
        motionEnabled = preferences.getBoolean("motion", true)
        homeSwipePreview = preferences.getBoolean("home_swipe_preview", true)
        crownCustomEnabled = preferences.getBoolean("crown", false)
        crownMode = CrownMode.entries.firstOrNull { it.name == preferences.getString("crown_mode", null) } ?: CrownMode.STANDARD
        crownSpeed = preferences.getInt("speed", 4).coerceIn(1, 8)
        crown = CrownDispatcher(crownMode, crownSpeed.toFloat())
        notesVisible = preferences.getBoolean("notes", true)
        previewName = s(S.dialog_preview_default)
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
                override fun canSwipeBack() = screen != Page.GALLERY
                override fun resolveBackPreview(): View? = resolveParentPreview()
                override fun onSwipeBackCommitted(dragOffsetX: Float, previewView: View?) = back(dragOffsetX)
                override fun canSwipeToHome() = screen == Page.GALLERY && homeSwipePreview
                override fun onSwipeToHomeCommitted(dragOffsetX: Float) =
                    MiniHomeExit.finishWithoutTransition(this@MainActivity, removeTask = true)
                override fun canSwipeForward() = screen == Page.GALLERY
                override fun resolveForwardPreview(): View = resolveSettingsForwardPreview()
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
                            clearAndAttach(reused)
                        }
                        finishRender()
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
        if (themeMode == MiniThemeMode.SYSTEM) rerender()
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
        if (::rootContainer.isInitialized) rootContainer.cancelActiveDrag()
        dropOffscreenPageCaches()
        super.onStop()
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_UI_HIDDEN || level >= TRIM_MEMORY_RUNNING_LOW) dropOffscreenPageCaches()
    }

    override fun onDestroy() {
        dialogHost.release()
        if (::rootContainer.isInitialized) {
            rootContainer.cancelActiveDrag()
            cancelContainerChildren()
        }
        cachedGalleryView = null
        cachedDirectoryView = null
        cachedSettingsView = null
        currentPageView = null
        currentScroll = null
        if (::backDispatcher.isInitialized) backDispatcher.unregister()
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

    private fun cancelContainerChildren() {
        for (i in 0 until rootContainer.childCount) MiniTransitions.cancelAndReset(rootContainer.getChildAt(i))
    }

    private fun clearAndAttach(view: View) {
        cancelContainerChildren()
        rootContainer.removeAllViews()
        rootContainer.addView(view, FrameLayout.LayoutParams(-1, -1))
    }

    private fun finishRender() {
        MiniWindowBars.updateAppearance(window, isDark)
        backDispatcher.sync(screen != Page.GALLERY)
        syncCrown()
        currentScroll?.let { scroll -> MiniScrollState.restore(scroll, positions[screen.ordinal]) { currentScroll === scroll } }
    }

    private fun dropOffscreenPageCaches() {
        if (cachedGalleryView !== currentPageView) cachedGalleryView = null
        if (cachedDirectoryView !== currentPageView) cachedDirectoryView = null
        if (cachedSettingsView !== currentPageView) cachedSettingsView = null
    }

    private fun makeUi() = MiniUi(MiniThemeHelper.wrapWidgetContext(this, isDark), tokens)

    private fun makePageShell(ui: MiniUi, pageId: Int): Triple<ViewGroup, ContentScrollView, LinearLayout> {
        val root = ui.page().apply { id = pageId }
        val body = ui.column(tokens.dimensions.spaceXs).apply { setPaddingRelative(0, dp(4), 0, dp(4)) }
        val scroll = ContentScrollView().apply {
            id = R.id.sample_scroll
            isSaveEnabled = false
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(body, ViewGroup.LayoutParams(-1, -2))
        }
        return Triple(root, scroll, body)
    }

    private fun resolveSettingsForwardPreview(): View {
        val existing = cachedSettingsView
        if (existing != null && cachedDarkState == isDark && cachedGradientState == gradient && settingsFrom == Page.GALLERY && existing !== currentPageView) {
            return existing
        }
        val ui = makeUi()
        val (root, scroll, body) = makePageShell(ui, R.id.sample_settings)
        root.addView(ui.header(s(S.settings), leadingAction = icon(ui, R.drawable.ic_back, S.back) { back() }), fullWidth())
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        buildSettingsHome(ui, body)
        cachedDarkState = isDark
        cachedGradientState = gradient
        cachedSettingsView = root
        return root
    }

    private fun findScrollView(view: View): ScrollView? {
        if (view is ScrollView) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) findScrollView(view.getChildAt(i))?.let { return it }
        }
        return null
    }

    private fun resolveParentPreview(): View? {
        if (cachedDarkState != isDark || cachedGradientState != gradient) return null
        val target = when (screen) {
            Page.GALLERY -> null
            Page.DIRECTORY, Page.COVER -> cachedGalleryView
            Page.SETTINGS -> if (settingsFrom == Page.DIRECTORY) cachedDirectoryView else cachedGalleryView
            Page.NOTE -> cachedDirectoryView
            else -> cachedSettingsView
        }
        return target?.takeIf { it !== currentPageView }
    }

    private fun parsePage(name: String): Page? = Page.entries.firstOrNull { it.name == name }

    private fun back(dragOffsetX: Float = 0f) = navigate(
        when (screen) {
            Page.GALLERY, Page.DIRECTORY, Page.COVER -> Page.GALLERY
            Page.SETTINGS -> settingsFrom
            Page.NOTE -> Page.DIRECTORY
            else -> Page.SETTINGS
        },
        Transition.POP,
        dragOffsetX,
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

    private fun isSettingsPage(page: Page) = page.ordinal in Page.SETTINGS.ordinal..Page.ABOUT.ordinal

    private fun rerender() {
        saveScroll()
        cachedGalleryView = null
        cachedDirectoryView = null
        cachedSettingsView = null
        render(Transition.NONE)
    }

    private fun syncCrown() {
        if (crown.mode != crownMode) crown = CrownDispatcher(crownMode, crownSpeed.toFloat())
        else if (crown.pixelsPerUnit != crownSpeed.toFloat()) crown.pixelsPerUnit = crownSpeed.toFloat()
        crown.target = currentScroll.takeIf { crownCustomEnabled && !dialogHost.isShowing }
        if (crown.target == null) crown.reset()
    }

    private fun saveSettings() {
        preferences.edit()
            .putString("theme_mode", themeMode.prefValue)
            .putBoolean("light", !isDark)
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
        val c = resources.configuration
        val d = tokens.dimensions
        val shortSide = minOf(c.screenWidthDp, c.screenHeightDp)
        val gutter = if (c.isScreenRound) maxOf(d.pageMargin, (shortSide * (d.roundHorizontalPercent / 100f)).roundToInt()) else 0
        return (c.screenWidthDp - gutter * 2).coerceAtLeast(0).toFloat()
    }

    private fun render(transition: Transition, dragOffsetX: Float = 0f) {
        crown.target = null
        rootContainer.tokens = tokens
        rootContainer.cancelActiveDrag()
        MiniWindowBars.configure(window, isDark)
        rootContainer.setBackgroundColor(Color.TRANSPARENT)

        val ui = makeUi()
        val pageId = when (screen) {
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
        val (root, scroll, body) = makePageShell(ui, pageId)
        val initialWidthDp = initialContentWidthDp()
        root.addView(navigation(ui, scroll, body, initialWidthDp), fullWidth())
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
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
        when (if (motionEnabled && !baseline) transition else Transition.NONE) {
            Transition.NONE -> clearAndAttach(root)
            Transition.PUSH -> MiniTransitions.pushHorizontal(rootContainer, previousView, root, tokens)
            Transition.POP -> {
                if (previousView != null) MiniTransitions.popHorizontal(rootContainer, previousView, root, dragOffsetX, tokens)
                else clearAndAttach(root)
            }
            Transition.FADE, Transition.FADE_PREV -> {
                clearAndAttach(root)
                MiniTransitions.enterFadeSlide(root, tokens, fromRight = transition == Transition.FADE)
            }
        }
        finishRender()
    }

    private fun navigation(ui: MiniUi, scroll: ContentScrollView, body: LinearLayout, initialWidthDp: Float): View {
        val title = s(
            when (screen) {
                Page.GALLERY, Page.COVER -> S.gallery
                Page.DIRECTORY, Page.NOTE -> S.directory
                Page.SETTINGS -> S.settings
                Page.SETTINGS_APPEARANCE -> S.section_appearance
                Page.SETTINGS_CROWN -> S.section_crown
                Page.SETTINGS_LANGUAGE -> S.section_language
                Page.SETTINGS_LIBRARY -> S.section_library
                Page.ABOUT -> S.section_about
            },
        )
        if (screen != Page.GALLERY && screen != Page.DIRECTORY) {
            return ui.header(title, leadingAction = icon(ui, R.drawable.ic_back, S.back) { back() })
        }
        val isGallery = screen == Page.GALLERY
        val switchPeer = { navigate(if (isGallery) Page.DIRECTORY else Page.GALLERY, if (isGallery) Transition.PUSH else Transition.POP) }
        val peer = icon(ui, if (isGallery) R.drawable.ic_notes else R.drawable.ic_gallery, if (isGallery) S.directory else S.gallery, R.id.sample_peer_link, switchPeer)
        val settings = icon(ui, R.drawable.ic_settings, S.settings, R.id.sample_settings_link) { navigate(Page.SETTINGS) }
        val links = LinearLayout(this).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            addView(peer)
            addView(settings)
        }
        val peerBelow = ui.button(s(if (isGallery) S.directory else S.gallery), MiniButtonStyle.SECONDARY, onClick = switchPeer).apply { visibility = View.GONE }
        body.addView(peerBelow, fullWidth())
        val applyNavWidth = { widthDp: Float ->
            val c = resources.configuration
            val inline = !c.isScreenRound && widthDp >= 166f && c.fontScale <= MiniLayout.MAX_TWO_COLUMN_FONT_SCALE
            peer.visibility = if (inline) View.VISIBLE else View.GONE
            peerBelow.visibility = if (inline) View.GONE else View.VISIBLE
        }
        applyNavWidth(initialWidthDp)
        scroll.onContentWidth = applyNavWidth
        return ui.header(title, action = links, onTitleClick = if (isGallery) ({ MiniHomeExit.finishWithoutTransition(this, removeTask = true) }) else null)
    }

    private fun buildGallery(ui: MiniUi, scroll: ContentScrollView, body: LinearLayout, initialWidthDp: Float) {
        val grid = ui.column(0)
        body.addView(grid, fullWidth())
        val cells = Array(fixtures.size) { index ->
            val f = fixtures[index]
            val title = s(f.album)
            val art = coverArt(this, f.scene)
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
            var start = 0
            while (start < cells.size) {
                val row = LinearLayout(this)
                for (col in 0 until columns) {
                    val idx = start + col
                    row.addView(
                        if (idx < cells.size) cells[idx] else View(this),
                        LinearLayout.LayoutParams(0, -2, 1f).apply { if (col > 0) marginStart = gap },
                    )
                }
                grid.addView(row, fullWidth().apply { if (start != 0) topMargin = gap })
                start += columns
            }
            currentColumns = columns
        }
        val c = resources.configuration
        arrange(MiniLayout.columns(initialWidthDp, c.fontScale, c.isScreenRound))
        val navWidth = scroll.onContentWidth
        scroll.onContentWidth = { width ->
            navWidth?.invoke(width)
            val cfg = resources.configuration
            arrange(MiniLayout.columns(width, cfg.fontScale, cfg.isScreenRound))
        }
    }

    private fun buildDirectory(ui: MiniUi, body: LinearLayout) {
        if (!notesVisible) {
            val restore = ui.button(s(S.restore_notes), useGradient = gradient && isDark) {
                notesVisible = true
                saveSettings()
                rerender()
            }
            body.addView(ui.status(MiniStatus.EMPTY, s(S.no_notes), action = restore), fullWidth())
            return
        }
        for (index in fixtures.indices) {
            val f = fixtures[index]
            val title = s(f.note)
            val subtitle = s(S.note_meta, s(S.note_format), s(S.note_date, f.day))
            val click = {
                activeIndex = index
                positions[Page.NOTE.ordinal] = 0
                navigate(Page.NOTE)
            }
            body.addView(if (baseline) nativeRow(this, tokens, title, subtitle, click) else ui.row(title, subtitle, onClick = click), fullWidth())
        }
    }

    private fun buildSettingsHome(ui: MiniUi, body: LinearLayout) {
        val themeSummary = s(when (themeMode) { MiniThemeMode.DARK -> S.theme_dark; MiniThemeMode.LIGHT -> S.theme_light; MiniThemeMode.SYSTEM -> S.theme_system })
        val crownSummary = if (!crownCustomEnabled) s(S.crown_summary_native) else {
            val short = s(when (crownMode) { CrownMode.STANDARD -> S.crown_mode_standard_short; CrownMode.VERTICAL_WHEEL -> S.crown_mode_wheel_short; CrownMode.ROTARY_ENCODER -> S.crown_mode_rotary_short })
            s(S.crown_summary_custom, short, crownSpeed)
        }
        val langSummary = s(when (languageTag) { "zh" -> S.lang_zh; "en" -> S.lang_en; else -> S.lang_system })
        val libSummary = s(if (notesVisible) S.library_summary_ready else S.library_summary_empty)
        val info = packageInfo()
        val versionSummary = s(S.about_version, info.versionName.orEmpty(), versionCodeOf(info))
        body.addView(entryRow(ui, S.section_appearance, themeSummary) { navigate(Page.SETTINGS_APPEARANCE) }, fullWidth())
        body.addView(entryRow(ui, S.section_crown, crownSummary) { navigate(Page.SETTINGS_CROWN) }, fullWidth())
        body.addView(entryRow(ui, S.section_language, langSummary) { navigate(Page.SETTINGS_LANGUAGE) }, fullWidth())
        body.addView(entryRow(ui, S.section_library, libSummary) { navigate(Page.SETTINGS_LIBRARY) }, fullWidth())
        body.addView(entryRow(ui, S.section_about, versionSummary) { navigate(Page.ABOUT) }, fullWidth())
        body.addView(
            ui.button(s(S.restore_defaults), MiniButtonStyle.DANGER) {
                showConfirmation(ui, S.restore_defaults, S.restore_defaults_message, S.restore, true) {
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
        val modes = arrayOf(MiniThemeMode.DARK, MiniThemeMode.LIGHT, MiniThemeMode.SYSTEM)
        body.addView(ui.radioGroup(listOf(s(S.theme_dark), s(S.theme_light), s(S.theme_system)), modes.indexOf(themeMode).coerceAtLeast(0)) { idx ->
            if (modes[idx] != themeMode) { themeMode = modes[idx]; saveSettings(); rerender() }
        }, fullWidth())
        body.addView(ui.motionSwitchRow(s(S.gradient_buttons), gradient && isDark) { gradient = it; saveSettings(); rerender() }.apply { isEnabled = isDark }, fullWidth())
        if (!isDark) {
            body.addView(text(s(S.gradient_buttons_dark_only), tokens.dimensions.captionSp, color = tokens.colors.muted).apply {
                setPaddingRelative(dp(tokens.dimensions.spaceMd), 0, dp(tokens.dimensions.spaceMd), 0)
            }, fullWidth())
        }
        body.addView(ui.motionSwitchRow(s(S.fullscreen_dialogs), fullscreenDialogs) { fullscreenDialogs = it; saveSettings() }, fullWidth())
        body.addView(ui.motionSwitchRow(s(S.motion_enabled), motionEnabled) { motionEnabled = it; saveSettings() }, fullWidth())
        body.addView(ui.motionSwitchRow(s(S.home_swipe_preview), homeSwipePreview) { homeSwipePreview = it; saveSettings() }, fullWidth())
    }

    private fun buildCrownSettings(ui: MiniUi, body: LinearLayout) {
        val modes = arrayOf(CrownMode.STANDARD, CrownMode.VERTICAL_WHEEL, CrownMode.ROTARY_ENCODER)
        val modeGroup = ui.radioGroup(listOf(s(S.crown_mode_standard), s(S.crown_mode_wheel), s(S.crown_mode_rotary)), modes.indexOf(crownMode).coerceAtLeast(0)) { idx ->
            crownMode = modes[idx]; saveSettings(); syncCrown()
        }.apply { isEnabled = crownCustomEnabled }
        val speedRow = ui.seekRow(s(S.crown_speed), 1..8, crownSpeed, { s(S.crown_speed_value, it) }) {
            crownSpeed = it; saveSettings(); syncCrown()
        }.apply { isEnabled = crownCustomEnabled }
        body.addView(ui.motionSwitchRow(s(S.crown_enabled), crownCustomEnabled) {
            crownCustomEnabled = it; modeGroup.isEnabled = it; speedRow.isEnabled = it; saveSettings(); syncCrown()
        }, fullWidth())
        body.addView(modeGroup, fullWidth())
        body.addView(speedRow, fullWidth())
    }

    private fun buildLanguageSettings(ui: MiniUi, body: LinearLayout) {
        val options = arrayOf("system", "zh", "en")
        body.addView(ui.radioGroup(listOf(s(S.lang_system), s(S.lang_zh), s(S.lang_en)), options.indexOf(languageTag).coerceAtLeast(0)) { idx ->
            if (options[idx] != languageTag) { languageTag = options[idx]; saveSettings(); recreate() }
        }, fullWidth())
    }

    private fun buildLibrarySettings(ui: MiniUi, body: LinearLayout) {
        body.addView(ui.button(s(S.dialog_preview), MiniButtonStyle.SECONDARY) { showInputDialogPreview(ui) }, fullWidth())
        if (notesVisible) {
            body.addView(ui.button(s(S.clear_notes), MiniButtonStyle.DANGER) {
                showConfirmation(ui, S.clear_notes, S.clear_notes_message, S.clear, true) {
                    notesVisible = false; positions[Page.DIRECTORY.ordinal] = 0; saveSettings(); rerender()
                }
            }, fullWidth())
        } else {
            body.addView(ui.button(s(S.restore_notes), useGradient = gradient && isDark) {
                notesVisible = true; saveSettings(); rerender()
            }, fullWidth())
        }
    }

    private fun buildAboutPage(ui: MiniUi, body: LinearLayout) {
        val info = packageInfo()
        val vn = info.versionName.orEmpty()
        val d = tokens.dimensions
        val c = tokens.colors
        val pad = dp(d.spaceMd)
        val card = ui.column(d.spaceXs).apply {
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply { cornerRadius = dp(d.radius).toFloat(); setColor(c.surface) }
        }
        val lines = arrayOf(
            getString(R.string.app_name),
            s(S.about_version, vn, versionCodeOf(info)),
            s(S.about_framework, vn),
            s(S.about_package, packageName),
            s(S.about_license),
            s(S.about_privacy),
        )
        for (i in lines.indices) {
            card.addView(text(lines[i], if (i == 0) d.bodySp else d.captionSp, i == 0, if (i == 0) c.onSurface else c.muted), fullWidth())
        }
        body.addView(card, fullWidth())
        body.addView(ui.button(s(S.check_updates), useGradient = gradient && isDark) { openReleasesPage(ui) }, fullWidth())
    }

    private fun openReleasesPage(ui: MiniUi) {
        val url = s(S.updates_url)
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: Exception) {
            val d = ui.dialog(
                s(S.check_updates),
                message = s(S.updates_no_handler, url),
                actions = listOf(
                    MiniAction(s(S.copy_address), MiniButtonStyle.PRIMARY) {
                        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(s(S.check_updates), url))
                        Toast.makeText(this, s(S.copied), Toast.LENGTH_SHORT).show()
                    },
                    MiniAction(s(S.close)) {},
                ),
                style = dialogStyle(),
            )
            MiniDialogSwipe.attach(d, tokens)
            dialogHost.show(d)
        }
    }

    private fun entryRow(ui: MiniUi, titleId: Int, summary: CharSequence, onClick: () -> Unit): View {
        val size = dp(18)
        val chevron = ImageView(ui.context).apply {
            layoutParams = LinearLayout.LayoutParams(size, size)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(R.drawable.ic_forward)
            imageTintList = ColorStateList.valueOf(tokens.colors.muted)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        return ui.itemRow(s(titleId), summary, trailing = chevron) { MiniHaptics.tap(chevron); onClick() }
    }

    private fun dialogStyle() = if (fullscreenDialogs) MiniConfirmStyle.FULLSCREEN else MiniConfirmStyle.CARD

    private fun showInputDialogPreview(ui: MiniUi) {
        val input = ui.textField(previewName, s(S.dialog_preview_hint))
        val errorText = text("", tokens.dimensions.captionSp, color = tokens.colors.danger).apply { visibility = View.GONE }
        val content = ui.column(tokens.dimensions.spaceXs).apply {
            addView(input, fullWidth())
            addView(errorText, fullWidth())
        }
        val d = ui.dialog(
            s(S.dialog_preview),
            content = content,
            actions = listOf(
                MiniAction(s(S.dialog_preview_save), MiniButtonStyle.PRIMARY, dismissOnClick = false) {
                    val trimmed = input.text.toString().trim()
                    if (trimmed.isEmpty()) { errorText.text = s(S.dialog_preview_empty); errorText.visibility = View.VISIBLE }
                    else { previewName = trimmed; dialogHost.dismiss() }
                },
                MiniAction(s(S.cancel)) {},
            ),
            style = dialogStyle(),
        )
        MiniDialogSwipe.attach(d, tokens)
        dialogHost.show(d)
    }

    private fun showConfirmation(ui: MiniUi, title: Int, message: Int, action: Int, destructive: Boolean = false, confirm: () -> Unit) {
        val d = ui.confirm(s(title), s(message), s(action), s(S.cancel), destructive, dialogStyle(), confirm)
        MiniDialogSwipe.attach(d, tokens)
        dialogHost.show(d)
    }

    private fun buildCover(ui: MiniUi, body: LinearLayout) {
        val f = fixtures[activeIndex]
        body.addView(ui.mediaCard().apply { bind(s(f.album), coverArt(this@MainActivity, f.scene)) }, fullWidth())
        val previous = icon(ui, R.drawable.ic_back, S.previous_album) { moveAlbum(-1) }.apply { isEnabled = activeIndex > 0 }
        val next = icon(ui, R.drawable.ic_forward, S.next_album) { moveAlbum(1) }.apply { isEnabled = activeIndex < fixtures.lastIndex }
        body.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(previous)
            addView(text(s(S.album_counter, activeIndex + 1, fixtures.size), tokens.dimensions.captionSp, color = tokens.colors.muted).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(next)
        }, fullWidth())
    }

    private fun moveAlbum(delta: Int) {
        activeIndex = (activeIndex + delta).coerceIn(fixtures.indices)
        positions[Page.COVER.ordinal] = 0
        render(if (delta < 0) Transition.FADE_PREV else Transition.FADE)
    }

    private fun buildNote(body: LinearLayout) {
        val f = fixtures[activeIndex]
        body.addView(text(s(f.note), tokens.dimensions.titleSp, true), fullWidth())
        body.addView(text(s(f.body), tokens.dimensions.bodySp).apply { setLineSpacing(dp(4).toFloat(), 1f) }, fullWidth())
    }

    private fun packageInfo() = packageManager.getPackageInfo(packageName, 0)
    private fun versionCodeOf(info: android.content.pm.PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()

    private fun icon(ui: MiniUi, drawable: Int, label: Int, viewId: Int = View.NO_ID, action: () -> Unit) =
        ui.iconButton(requireNotNull(getDrawable(drawable)), s(label), action).apply { id = viewId }

    private fun fullWidth() = LinearLayout.LayoutParams(-1, -2)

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
                post { if (isAttachedToWindow && currentScroll === this) onContentWidth?.invoke(widthDp) }
            }
        }
    }
}
