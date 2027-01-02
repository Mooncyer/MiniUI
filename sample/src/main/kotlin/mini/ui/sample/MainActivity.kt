package mini.ui.sample

import android.app.Activity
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
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale
import kotlin.math.roundToInt
import mini.ui.CrownDiagnostics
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

class MainActivity : Activity() {
    private enum class Page {
        HOME,
        BUTTONS,
        INPUTS,
        CARDS,
        STATUS,
        DIALOGS,
        ACTION_PAGE,
        MOTION,
        CROWN_DIAG,
        TOKENS,
        SETTINGS,
        SETTINGS_APPEARANCE,
        SETTINGS_CROWN,
        SETTINGS_LANGUAGE,
        ABOUT,
    }

    private enum class Transition { NONE, PUSH, POP, FADE, FADE_PREV }

    private val positions = IntArray(Page.entries.size)
    private lateinit var preferences: android.content.SharedPreferences
    private var crown = CrownDispatcher(mode = CrownMode.STANDARD, pixelsPerUnit = 4f)
    private val dialogHost = MiniDialogHost { syncCrown() }
    private lateinit var backDispatcher: MiniBackDispatcher
    private lateinit var rootContainer: MiniSwipeBackLayout

    private var screen = Page.HOME
    private var currentScroll: ScrollView? = null
    private var currentPageView: View? = null
    private var cachedHomeView: View? = null
    private var cachedSettingsView: View? = null
    private var cachedDarkState = true
    private var cachedGradientState = false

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

    // Demo UI state kept in Activity so theme switch / rebuild never loses values.
    private var demoNativeSwitch = true
    private var demoMotionSwitch = false
    private var demoSeekDefault = 4
    private var demoSeekOffset = 14
    private var demoRadioIndex = 0
    private var demoTextValue = ""
    private var statusStep = 0
    private var actionPageCentered = false
    private var dialogLabel = ""
    private var crownDiagText: TextView? = null
    private var lastCrownLog = ""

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
        dialogLabel = savedInstanceState?.getString("dialog_label") ?: s(S.dialog_input_default)
        statusStep = savedInstanceState?.getInt("status_step", 0) ?: 0
        actionPageCentered = savedInstanceState?.getBoolean("action_centered", false) ?: false
        demoNativeSwitch = savedInstanceState?.getBoolean("demo_native_switch", true) ?: true
        demoMotionSwitch = savedInstanceState?.getBoolean("demo_motion_switch", false) ?: false
        demoSeekDefault = savedInstanceState?.getInt("demo_seek_default", 4) ?: 4
        demoSeekOffset = savedInstanceState?.getInt("demo_seek_offset", 14) ?: 14
        demoRadioIndex = savedInstanceState?.getInt("demo_radio_index", 0) ?: 0
        demoTextValue = savedInstanceState?.getString("demo_text_value").orEmpty()

        screen = savedInstanceState?.getString("screen")?.let(::parsePage)
            ?: intent.getStringExtra("page")?.let(::parsePageIgnoreCase)
            ?: Page.HOME
        savedInstanceState?.getIntArray("positions")?.takeIf { it.size == positions.size }?.copyInto(positions)

        rootContainer = MiniSwipeBackLayout(this, tokens).apply {
            setBackgroundColor(Color.TRANSPARENT)
            fullScreenSwipeEnabled = true
            hapticFeedbackEnabledOnCommit = true
            callbacks = object : MiniSwipeBackCallbacks {
                override fun canSwipeBack() = screen != Page.HOME
                override fun resolveBackPreview(): View? = resolveParentPreview()
                override fun onSwipeBackCommitted(dragOffsetX: Float, previewView: View?) = back(dragOffsetX)
                override fun canSwipeToHome() = screen == Page.HOME && homeSwipePreview
                override fun onSwipeToHomeCommitted(dragOffsetX: Float) =
                    MiniHomeExit.finishWithoutTransition(this@MainActivity, removeTask = true)
                override fun canSwipeForward() = screen == Page.HOME
                override fun resolveForwardPreview(): View = resolveSettingsForwardPreview()
                override fun onSwipeForwardCommitted(dragOffsetX: Float, previewView: View?, outgoingView: View?) {
                    saveScroll()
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
        outState.putString("theme_mode", themeMode.prefValue)
        outState.putBoolean("gradient", gradient)
        outState.putString("dialog_label", dialogLabel)
        outState.putInt("status_step", statusStep)
        outState.putBoolean("action_centered", actionPageCentered)
        outState.putBoolean("demo_native_switch", demoNativeSwitch)
        outState.putBoolean("demo_motion_switch", demoMotionSwitch)
        outState.putInt("demo_seek_default", demoSeekDefault)
        outState.putInt("demo_seek_offset", demoSeekOffset)
        outState.putInt("demo_radio_index", demoRadioIndex)
        outState.putString("demo_text_value", demoTextValue)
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
        cachedHomeView = null
        cachedSettingsView = null
        currentPageView = null
        currentScroll = null
        crownDiagText = null
        if (::backDispatcher.isInitialized) backDispatcher.unregister()
        crown.target = null
        super.onDestroy()
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (screen == Page.CROWN_DIAG && event.actionMasked == MotionEvent.ACTION_SCROLL) {
            lastCrownLog = CrownDiagnostics.describe(event)
            crownDiagText?.text = lastCrownLog
        }
        return (crownCustomEnabled && crown.dispatch(event)) || super.dispatchGenericMotionEvent(event)
    }

    @Deprecated("Fallback for API < 33; API 33+ uses OnBackInvokedDispatcher.")
    override fun onBackPressed() {
        if (!backDispatcher.handleLegacyBack(screen != Page.HOME)) {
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
        backDispatcher.sync(screen != Page.HOME)
        syncCrown()
        currentScroll?.let { scroll -> MiniScrollState.restore(scroll, positions[screen.ordinal]) { currentScroll === scroll } }
    }

    private fun dropOffscreenPageCaches() {
        if (cachedHomeView !== currentPageView) cachedHomeView = null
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
        if (existing != null && cachedDarkState == isDark && cachedGradientState == gradient && existing !== currentPageView) {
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
            Page.HOME -> null
            Page.SETTINGS_APPEARANCE, Page.SETTINGS_CROWN, Page.SETTINGS_LANGUAGE, Page.ABOUT -> cachedSettingsView
            else -> cachedHomeView
        }
        return target?.takeIf { it !== currentPageView }
    }

    private fun parsePage(name: String): Page? = Page.entries.firstOrNull { it.name == name }

    private fun parsePageIgnoreCase(name: String): Page? = Page.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }

    private fun back(dragOffsetX: Float = 0f) = navigate(
        when (screen) {
            Page.SETTINGS_APPEARANCE, Page.SETTINGS_CROWN, Page.SETTINGS_LANGUAGE, Page.ABOUT -> Page.SETTINGS
            else -> Page.HOME
        },
        Transition.POP,
        dragOffsetX,
    )

    private fun saveScroll() {
        currentScroll?.let { positions[screen.ordinal] = it.scrollY }
    }

    private fun navigate(next: Page, transition: Transition = Transition.PUSH, dragOffsetX: Float = 0f) {
        saveScroll()
        screen = next
        render(transition, dragOffsetX)
    }

    private fun rerender() {
        saveScroll()
        cachedHomeView = null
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
        crownDiagText = null
        rootContainer.tokens = tokens
        rootContainer.cancelActiveDrag()
        MiniWindowBars.configure(window, isDark)
        rootContainer.setBackgroundColor(Color.TRANSPARENT)

        val ui = makeUi()
        val pageView: View
        val scrollView: ScrollView

        if (screen == Page.ACTION_PAGE) {
            val scaffold = buildActionPageScaffold(ui)
            scaffold.page.id = R.id.sample_action_page
            scaffold.scroll.id = R.id.sample_scroll
            scaffold.scroll.isSaveEnabled = false
            pageView = scaffold.page
            scrollView = scaffold.scroll
        } else {
            val pageId = when (screen) {
                Page.HOME -> R.id.sample_home
                Page.BUTTONS -> R.id.sample_buttons
                Page.INPUTS -> R.id.sample_inputs
                Page.CARDS -> R.id.sample_cards
                Page.STATUS -> R.id.sample_status
                Page.DIALOGS -> R.id.sample_dialogs
                Page.ACTION_PAGE -> R.id.sample_action_page
                Page.MOTION -> R.id.sample_motion
                Page.CROWN_DIAG -> R.id.sample_crown_diag
                Page.TOKENS -> R.id.sample_tokens
                Page.SETTINGS -> R.id.sample_settings
                Page.SETTINGS_APPEARANCE -> R.id.sample_settings_appearance
                Page.SETTINGS_CROWN -> R.id.sample_settings_crown
                Page.SETTINGS_LANGUAGE -> R.id.sample_settings_language
                Page.ABOUT -> R.id.sample_about
            }
            val (root, scroll, body) = makePageShell(ui, pageId)
            val initialWidthDp = initialContentWidthDp()
            root.addView(buildHeader(ui), fullWidth())
            root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
            when (screen) {
                Page.HOME -> buildHome(ui, body)
                Page.BUTTONS -> buildButtons(ui, body)
                Page.INPUTS -> buildInputs(ui, body)
                Page.CARDS -> buildCards(ui, scroll, body, initialWidthDp)
                Page.STATUS -> buildStatus(ui, body)
                Page.DIALOGS -> buildDialogs(ui, body)
                Page.ACTION_PAGE -> Unit
                Page.MOTION -> buildMotion(ui, body)
                Page.CROWN_DIAG -> buildCrownDiag(ui, body)
                Page.TOKENS -> buildTokens(ui, body)
                Page.SETTINGS -> buildSettingsHome(ui, body)
                Page.SETTINGS_APPEARANCE -> buildAppearanceSettings(ui, body)
                Page.SETTINGS_CROWN -> buildCrownSettings(ui, body)
                Page.SETTINGS_LANGUAGE -> buildLanguageSettings(ui, body)
                Page.ABOUT -> buildAboutPage(ui, body)
            }
            pageView = root
            scrollView = scroll
        }

        cachedDarkState = isDark
        cachedGradientState = gradient
        when (screen) {
            Page.HOME -> cachedHomeView = pageView
            Page.SETTINGS -> cachedSettingsView = pageView
            else -> Unit
        }

        val previousView = currentPageView
        currentPageView = pageView
        currentScroll = scrollView
        when (if (motionEnabled && !baseline) transition else Transition.NONE) {
            Transition.NONE -> clearAndAttach(pageView)
            Transition.PUSH -> MiniTransitions.pushHorizontal(rootContainer, previousView, pageView, tokens)
            Transition.POP -> {
                if (previousView != null) MiniTransitions.popHorizontal(rootContainer, previousView, pageView, dragOffsetX, tokens)
                else clearAndAttach(pageView)
            }
            Transition.FADE, Transition.FADE_PREV -> {
                clearAndAttach(pageView)
                MiniTransitions.enterFadeSlide(pageView, tokens, fromRight = transition == Transition.FADE)
            }
        }
        finishRender()
    }

    private fun buildHeader(ui: MiniUi): View {
        if (screen == Page.HOME) {
            val settingsBtn = icon(ui, R.drawable.ic_settings, S.settings, R.id.sample_settings_link) {
                navigate(Page.SETTINGS)
            }
            return ui.header(
                title = getString(R.string.app_name),
                action = settingsBtn,
                onTitleClick = { MiniHomeExit.finishWithoutTransition(this, removeTask = true) },
            ).also { header ->
                ((header as? LinearLayout)?.getChildAt(0) as? TextView)?.contentDescription = s(S.exit_app)
            }
        }
        val title = s(
            when (screen) {
                Page.HOME -> S.settings
                Page.BUTTONS -> S.nav_buttons
                Page.INPUTS -> S.nav_inputs
                Page.CARDS -> S.nav_cards
                Page.STATUS -> S.nav_status
                Page.DIALOGS -> S.nav_dialogs
                Page.ACTION_PAGE -> S.nav_action_page
                Page.MOTION -> S.nav_motion
                Page.CROWN_DIAG -> S.nav_crown_diag
                Page.TOKENS -> S.nav_tokens
                Page.SETTINGS -> S.settings
                Page.SETTINGS_APPEARANCE -> S.section_appearance
                Page.SETTINGS_CROWN -> S.section_crown
                Page.SETTINGS_LANGUAGE -> S.section_language
                Page.ABOUT -> S.section_about
            },
        )
        return ui.header(title, leadingAction = icon(ui, R.drawable.ic_back, S.back) { back() }, onTitleClick = { back() })
    }

    private fun buildHome(ui: MiniUi, body: LinearLayout) {
        body.addView(ui.sectionHeader(s(S.home_group_components)), fullWidth())
        body.addView(homeEntry(ui, R.drawable.ic_components, S.nav_buttons, S.nav_buttons_sub) { navigate(Page.BUTTONS) }, fullWidth())
        body.addView(homeEntry(ui, R.drawable.ic_components, S.nav_inputs, S.nav_inputs_sub) { navigate(Page.INPUTS) }, fullWidth())
        body.addView(homeEntry(ui, R.drawable.ic_components, S.nav_cards, S.nav_cards_sub) { navigate(Page.CARDS) }, fullWidth())

        body.addView(ui.sectionHeader(s(S.home_group_overlays)), fullWidth())
        body.addView(homeEntry(ui, R.drawable.ic_layers, S.nav_status, S.nav_status_sub) { navigate(Page.STATUS) }, fullWidth())
        body.addView(homeEntry(ui, R.drawable.ic_layers, S.nav_dialogs, S.nav_dialogs_sub) { navigate(Page.DIALOGS) }, fullWidth())
        body.addView(homeEntry(ui, R.drawable.ic_layers, S.nav_action_page, S.nav_action_page_sub) { navigate(Page.ACTION_PAGE) }, fullWidth())

        body.addView(ui.sectionHeader(s(S.home_group_interaction)), fullWidth())
        body.addView(homeEntry(ui, R.drawable.ic_motion, S.nav_motion, S.nav_motion_sub) { navigate(Page.MOTION) }, fullWidth())
        body.addView(homeEntry(ui, R.drawable.ic_crown, S.nav_crown_diag, S.nav_crown_diag_sub) { navigate(Page.CROWN_DIAG) }, fullWidth())

        body.addView(ui.sectionHeader(s(S.home_group_system)), fullWidth())
        body.addView(homeEntry(ui, R.drawable.ic_tokens, S.nav_tokens, S.nav_tokens_sub) { navigate(Page.TOKENS) }, fullWidth())
        body.addView(homeEntry(ui, R.drawable.ic_settings, S.settings, S.nav_settings_sub) { navigate(Page.SETTINGS) }, fullWidth())
    }

    private fun buildButtons(ui: MiniUi, body: LinearLayout) {
        body.addView(ui.sectionHeader(s(S.btn_section_styles)), fullWidth())
        body.addView(ui.button(s(S.btn_primary), MiniButtonStyle.PRIMARY) { showToast(s(S.btn_clicked, s(S.btn_primary))) }, fullWidth())
        body.addView(ui.button(s(S.btn_gradient), MiniButtonStyle.PRIMARY, useGradient = true) { showToast(s(S.btn_clicked, s(S.btn_gradient))) }, fullWidth())
        body.addView(caption(s(S.btn_gradient_hint)), fullWidth())
        body.addView(ui.button(s(S.btn_secondary), MiniButtonStyle.SECONDARY) { showToast(s(S.btn_clicked, s(S.btn_secondary))) }, fullWidth())
        body.addView(ui.button(s(S.btn_danger), MiniButtonStyle.DANGER) { showToast(s(S.btn_clicked, s(S.btn_danger))) }, fullWidth())
        body.addView(ui.button(s(S.btn_disabled), MiniButtonStyle.PRIMARY) {}.apply { isEnabled = false }, fullWidth())

        body.addView(ui.sectionHeader(s(S.btn_section_icons)), fullWidth())
        val iconRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPaddingRelative(dp(tokens.dimensions.spaceMd), dp(tokens.dimensions.spaceXs), dp(tokens.dimensions.spaceMd), dp(tokens.dimensions.spaceXs))
            addView(icon(ui, R.drawable.ic_back, S.back) { showToast(s(S.btn_clicked, s(S.back))) })
            addView(icon(ui, R.drawable.ic_forward, S.nav_buttons) { showToast(s(S.btn_clicked, s(S.nav_buttons))) })
            addView(icon(ui, R.drawable.ic_settings, S.settings) { showToast(s(S.btn_clicked, s(S.settings))) })
            addView(icon(ui, R.drawable.ic_tokens, S.nav_tokens) {}.apply { isEnabled = false })
        }
        body.addView(iconRow, fullWidth())

        body.addView(ui.sectionHeader(s(S.btn_section_feedback)), fullWidth())
        val scaleBtn = ui.button(s(S.btn_press_scale), MiniButtonStyle.SECONDARY) {
            showToast(s(S.btn_clicked, s(S.btn_press_scale)))
        }
        MiniTransitions.attachPressScale(scaleBtn, tokens)
        body.addView(scaleBtn, fullWidth())
        body.addView(ui.button(s(S.btn_haptics), MiniButtonStyle.SECONDARY) {
            MiniHaptics.tap(body)
            showToast(s(S.btn_clicked, s(S.btn_haptics)))
        }, fullWidth())
    }

    private fun buildInputs(ui: MiniUi, body: LinearLayout) {
        body.addView(ui.sectionHeader(s(S.input_section_switches)), fullWidth())
        body.addView(ui.switchRow(s(S.input_switch_native), demoNativeSwitch) { demoNativeSwitch = it }, fullWidth())
        lateinit var guardSwitch: mini.ui.MiniSwitchRow
        guardSwitch = ui.switchRow(s(S.input_switch_guard), false) {
            guardSwitch.isChecked = false
            showToast(s(S.input_guard_toast))
        }
        body.addView(guardSwitch, fullWidth())
        body.addView(ui.motionSwitchRow(s(S.input_switch_motion), demoMotionSwitch) { demoMotionSwitch = it }, fullWidth())
        body.addView(ui.motionSwitchRow(s(S.input_switch_disabled), true) {}.apply { isEnabled = false }, fullWidth())

        body.addView(ui.sectionHeader(s(S.input_section_seek)), fullWidth())
        body.addView(ui.seekRow(s(S.input_seek_default), 0..10, demoSeekDefault) { demoSeekDefault = it }, fullWidth())
        body.addView(ui.seekRow(s(S.input_seek_offset), 10..20, demoSeekOffset, { s(S.input_seek_unit, it) }) { demoSeekOffset = it }, fullWidth())
        body.addView(ui.seekRow(s(S.input_seek_disabled), 0..5, 3) {}.apply { isEnabled = false }, fullWidth())

        body.addView(ui.sectionHeader(s(S.input_section_radio)), fullWidth())
        val radioState = caption(s(S.input_radio_state, demoRadioIndex))
        val radio = ui.radioGroup(listOf(s(S.input_radio_a), s(S.input_radio_b), s(S.input_radio_c)), demoRadioIndex) { idx ->
            demoRadioIndex = idx
            radioState.text = s(S.input_radio_state, idx)
        }
        body.addView(radio, fullWidth())
        body.addView(radioState, fullWidth())
        body.addView(ui.button(s(S.input_radio_clear), MiniButtonStyle.SECONDARY) {
            demoRadioIndex = -1
            radio.selectedIndex = -1
            radioState.text = s(S.input_radio_state, -1)
        }, fullWidth())

        body.addView(ui.sectionHeader(s(S.input_section_text)), fullWidth())
        val countLabel = caption(s(S.input_text_count, demoTextValue.length))
        val field = ui.textField(demoTextValue, s(S.input_text_hint))
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(e: Editable?) {
                demoTextValue = e?.toString().orEmpty()
                countLabel.text = s(S.input_text_count, demoTextValue.length)
            }
        })
        body.addView(field, fullWidth())
        body.addView(countLabel, fullWidth())
        body.addView(ui.button(s(S.input_text_clear), MiniButtonStyle.SECONDARY) {
            field.setText("")
        }, fullWidth())
    }

    private fun buildCards(ui: MiniUi, scroll: ContentScrollView, body: LinearLayout, initialWidthDp: Float) {
        val layoutInfo = caption("")
        body.addView(layoutInfo, fullWidth())

        body.addView(ui.sectionHeader(s(S.cards_section_rows)), fullWidth())
        val basicTitle = s(S.cards_row_basic)
        val basicSub = s(S.cards_row_basic_sub)
        val basicRow = if (baseline) {
            nativeRow(this, tokens, basicTitle, basicSub) { showToast(s(S.btn_clicked, basicTitle)) }
        } else {
            ui.row(
                title = basicTitle,
                subtitle = basicSub,
                onLongClick = {
                    MiniHaptics.tap(body)
                    showToast(s(S.cards_long_press, basicTitle))
                    true
                },
            ) { showToast(s(S.btn_clicked, basicTitle)) }
        }
        body.addView(basicRow, fullWidth())
        body.addView(homeEntry(ui, R.drawable.ic_layers, S.cards_row_slots, S.cards_row_slots_sub) {
            showToast(s(S.btn_clicked, s(S.cards_row_slots)))
        }, fullWidth())

        body.addView(ui.sectionHeader(s(S.cards_section_media)), fullWidth())
        val grid = ui.column(0)
        body.addView(grid, fullWidth())
        val cells = Array(swatchFixtures.size + 1) { index ->
            if (index < swatchFixtures.size) {
                val f = swatchFixtures[index]
                val title = s(f.title)
                val art = coverArt(this, f.scene)
                val click = { showToast(s(S.btn_clicked, title)) }
                if (baseline) nativeMediaCard(this, tokens, title, art, click) else ui.mediaCard().apply { bind(title, art, click) }
            } else {
                ui.mediaCard().apply {
                    bind(s(S.cards_disabled_card), coverArt(this@MainActivity, 2), null)
                    isEnabled = false
                }
            }
        }
        var currentColumns = 0
        fun arrange(widthDp: Float) {
            val cfg = resources.configuration
            val cols = MiniLayout.columns(widthDp, cfg.fontScale, cfg.isScreenRound)
            layoutInfo.text = s(
                S.cards_layout_info,
                widthDp.roundToInt(),
                String.format(Locale.US, "%.2f", cfg.fontScale),
                s(if (cfg.isScreenRound) S.cards_shape_round else S.cards_shape_rect),
                cols,
            )
            if (currentColumns == cols) return
            for (cell in cells) (cell.parent as? ViewGroup)?.removeView(cell)
            grid.removeAllViews()
            val gap = dp(tokens.dimensions.mediaGap)
            var start = 0
            while (start < cells.size) {
                val row = LinearLayout(this)
                for (col in 0 until cols) {
                    val idx = start + col
                    row.addView(
                        if (idx < cells.size) cells[idx] else View(this),
                        LinearLayout.LayoutParams(0, -2, 1f).apply { if (col > 0) marginStart = gap },
                    )
                }
                grid.addView(row, fullWidth().apply { if (start != 0) topMargin = gap })
                start += cols
            }
            currentColumns = cols
        }
        arrange(initialWidthDp)
        scroll.onContentWidth = { width -> arrange(width) }
    }

    private fun buildStatus(ui: MiniUi, body: LinearLayout) {
        val host = FrameLayout(this).apply { id = R.id.sample_status_host }
        body.addView(host, fullWidth())

        fun showState(step: Int, animate: Boolean) {
            statusStep = step % 3
            val statusView = when (statusStep) {
                0 -> ui.status(MiniStatus.EMPTY, s(S.status_empty_title), s(S.status_empty_detail))
                1 -> ui.status(MiniStatus.LOADING, s(S.status_loading_title), s(S.status_loading_detail))
                else -> ui.status(
                    MiniStatus.ERROR,
                    s(S.status_error_title),
                    s(S.status_error_detail),
                    action = ui.button(s(S.status_retry), MiniButtonStyle.SECONDARY) { showState(1, animate = true) },
                )
            }
            if (animate && motionEnabled && !baseline) {
                MiniTransitions.swapContent(host, statusView, tokens)
            } else {
                host.removeAllViews()
                host.addView(statusView, FrameLayout.LayoutParams(-1, -2))
            }
        }
        showState(statusStep, animate = false)
        body.addView(ui.button(s(S.status_next), MiniButtonStyle.PRIMARY, useGradient = gradient && isDark) {
            showState(statusStep + 1, animate = true)
        }, fullWidth())
    }

    private fun buildDialogs(ui: MiniUi, body: LinearLayout) {
        body.addView(ui.motionSwitchRow(s(S.dialog_style_label), fullscreenDialogs) {
            fullscreenDialogs = it
            saveSettings()
        }, fullWidth())
        body.addView(caption(s(S.dialog_swipe_hint)), fullWidth())
        body.addView(ui.button(s(S.dialog_confirm_normal), MiniButtonStyle.PRIMARY, useGradient = gradient && isDark) {
            showConfirmation(ui, S.dialog_confirm_normal, S.dialog_confirm_normal_msg, S.confirm, false) {
                showToast(s(S.dialog_confirm_ok))
            }
        }, fullWidth())
        body.addView(ui.button(s(S.dialog_confirm_danger), MiniButtonStyle.DANGER) {
            showConfirmation(ui, S.dialog_confirm_danger, S.dialog_confirm_danger_msg, S.dialog_execute, true) {
                showToast(s(S.dialog_confirm_ok))
            }
        }, fullWidth())
        val currentValueLabel = caption(s(S.dialog_current_value, dialogLabel))
        body.addView(ui.button(s(S.dialog_custom_input), MiniButtonStyle.SECONDARY) {
            showInputDialogPreview(ui) { saved ->
                currentValueLabel.text = s(S.dialog_current_value, saved)
            }
        }, fullWidth())
        body.addView(currentValueLabel, fullWidth())
    }

    private fun buildActionPageScaffold(ui: MiniUi) = ui.actionPage(
        title = if (actionPageCentered) null else s(S.nav_action_page),
        leadingAction = if (actionPageCentered) null else icon(ui, R.drawable.ic_back, S.back) { back() },
        actions = listOf(
            MiniAction(
                label = s(if (actionPageCentered) S.action_mode_header else S.action_mode_centered),
                style = MiniButtonStyle.SECONDARY,
            ) {
                actionPageCentered = !actionPageCentered
                render(Transition.FADE)
            },
            MiniAction(s(S.action_item_primary), MiniButtonStyle.PRIMARY, useGradient = true) {
                showToast(s(S.btn_clicked, s(S.action_item_primary)))
            },
            MiniAction(s(S.action_item_secondary), MiniButtonStyle.SECONDARY) {
                showToast(s(S.btn_clicked, s(S.action_item_secondary)))
            },
            MiniAction(s(S.action_item_danger), MiniButtonStyle.DANGER) {
                showToast(s(S.btn_clicked, s(S.action_item_danger)))
            },
            MiniAction(s(S.action_item_disabled), MiniButtonStyle.SECONDARY, enabled = false) {},
            MiniAction(s(S.action_item_back), MiniButtonStyle.SECONDARY) { back() },
        ),
    )

    private fun buildMotion(ui: MiniUi, body: LinearLayout) {
        body.addView(ui.sectionHeader(s(S.motion_section_primitives)), fullWidth())
        val previewCard = ui.column(tokens.dimensions.spaceXs).apply {
            val pad = dp(tokens.dimensions.spaceMd)
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                cornerRadius = dp(tokens.dimensions.radius).toFloat()
                setColor(tokens.colors.surface)
            }
            addView(text(s(S.motion_card_label), tokens.dimensions.bodySp, bold = true, color = tokens.colors.onSurface), fullWidth())
            addView(text(s(S.motion_card_sub), tokens.dimensions.captionSp, color = tokens.colors.muted), fullWidth())
        }
        MiniTransitions.attachPressScale(previewCard, tokens)
        body.addView(previewCard, fullWidth())
        body.addView(ui.button(s(S.motion_fade_right), MiniButtonStyle.SECONDARY) {
            MiniTransitions.enterFadeSlide(previewCard, tokens, fromRight = true)
        }, fullWidth())
        body.addView(ui.button(s(S.motion_fade_left), MiniButtonStyle.SECONDARY) {
            MiniTransitions.enterFadeSlide(previewCard, tokens, fromRight = false)
        }, fullWidth())

        body.addView(ui.sectionHeader(s(S.motion_section_protected)), fullWidth())
        body.addView(caption(s(S.motion_protected_hint)), fullWidth())
        body.addView(ui.seekRow("SeekBar", 0..100, 45) {}, fullWidth())
        val hScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            val strip = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                for (i in 1..6) {
                    val chip = TextView(this@MainActivity).apply {
                        text = s(S.motion_hscroll_item, i)
                        textSize = tokens.dimensions.captionSp.toFloat()
                        setTextColor(tokens.colors.onSurface)
                        setPadding(dp(12), dp(10), dp(12), dp(10))
                        background = GradientDrawable().apply {
                            cornerRadius = dp(tokens.dimensions.radius).toFloat()
                            setColor(tokens.colors.surface)
                        }
                    }
                    addView(chip, LinearLayout.LayoutParams(-2, -2).apply { if (i > 1) marginStart = dp(6) })
                }
            }
            addView(strip, FrameLayout.LayoutParams(-2, -2))
        }
        body.addView(hScroll, fullWidth())
        body.addView(ui.textField("", s(S.motion_edit_hint)), fullWidth())
    }

    private fun buildCrownDiag(ui: MiniUi, body: LinearLayout) {
        val d = tokens.dimensions
        val pad = dp(d.spaceMd)
        val diagCard = ui.column(d.spaceXs).apply {
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                cornerRadius = dp(d.radius).toFloat()
                setColor(tokens.colors.surface)
            }
            addView(text(s(S.crown_diag_mode, crownMode.name, crownSpeed.toString()), d.captionSp, color = tokens.colors.muted), fullWidth())
            addView(text(s(S.crown_diag_custom, s(if (crownCustomEnabled) S.crown_diag_on else S.crown_diag_off)), d.captionSp, color = tokens.colors.accent), fullWidth())
            val eventView = text(lastCrownLog.ifEmpty { s(S.crown_diag_waiting) }, d.captionSp, color = tokens.colors.onSurface)
            crownDiagText = eventView
            addView(eventView, fullWidth())
        }
        body.addView(diagCard, fullWidth())
        body.addView(ui.sectionHeader(s(S.crown_diag_list_title)), fullWidth())
        for (i in 1..14) {
            body.addView(ui.row(s(S.crown_diag_item, i)) { showToast(s(S.crown_diag_item, i)) }, fullWidth())
        }
    }

    private fun buildTokens(ui: MiniUi, body: LinearLayout) {
        val c = tokens.colors
        val d = tokens.dimensions
        val m = tokens.motion
        val themeLabel = s(if (isDark) S.theme_dark else S.theme_light)
        body.addView(ui.sectionHeader(s(S.tokens_section_colors, themeLabel)), fullWidth())
        val roles = listOf(
            "background" to c.background,
            "surface" to c.surface,
            "onBackground" to c.onBackground,
            "onSurface" to c.onSurface,
            "muted" to c.muted,
            "accent" to c.accent,
            "onAccent" to c.onAccent,
            "outline" to c.outline,
            "focus" to c.focus,
            "danger" to c.danger,
            "pressOverlay" to c.pressOverlay,
            "neutralRipple" to c.neutralRipple,
        )
        roles.forEach { (name, color) ->
            val swatch = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
                background = GradientDrawable().apply {
                    cornerRadius = dp(6).toFloat()
                    setColor(color)
                    setStroke(dp(1).coerceAtLeast(1), c.outline)
                }
            }
            val hex = String.format(Locale.US, "#%08X", color)
            body.addView(ui.itemRow(name, hex, leading = swatch) {}, fullWidth())
        }

        if (isDark && tokens.gradient != null) {
            body.addView(ui.sectionHeader(s(S.tokens_section_gradient)), fullWidth())
            body.addView(ui.button(s(S.btn_gradient), MiniButtonStyle.PRIMARY, useGradient = true) {}, fullWidth())
        }

        body.addView(ui.sectionHeader(s(S.tokens_section_type)), fullWidth())
        body.addView(text(s(S.tokens_type_title, d.titleSp), d.titleSp, bold = true).apply {
            setPaddingRelative(dp(d.spaceMd), 0, dp(d.spaceMd), 0)
        }, fullWidth())
        body.addView(text(s(S.tokens_type_body, d.bodySp), d.bodySp).apply {
            setPaddingRelative(dp(d.spaceMd), 0, dp(d.spaceMd), 0)
        }, fullWidth())
        body.addView(text(s(S.tokens_type_caption, d.captionSp), d.captionSp, color = c.muted).apply {
            setPaddingRelative(dp(d.spaceMd), 0, dp(d.spaceMd), 0)
        }, fullWidth())

        body.addView(ui.sectionHeader(s(S.tokens_section_dims)), fullWidth())
        body.addView(caption(s(S.tokens_dims_text, d.spaceXs, d.spaceSm, d.spaceMd, d.touchMin, d.radius, d.mediaRadius)), fullWidth())

        body.addView(ui.sectionHeader(s(S.tokens_section_motion)), fullWidth())
        body.addView(
            caption(
                s(
                    S.tokens_motion_text,
                    m.pageEnterMs,
                    m.pageExitMs,
                    m.stateFadeMs,
                    m.pressMs,
                    m.releaseMs,
                    String.format(Locale.US, "%.2f", m.dialogDimDark),
                    String.format(Locale.US, "%.2f", m.dialogDimLight),
                ),
            ),
            fullWidth(),
        )
    }

    private fun buildSettingsHome(ui: MiniUi, body: LinearLayout) {
        val themeSummary = s(when (themeMode) { MiniThemeMode.DARK -> S.theme_dark; MiniThemeMode.LIGHT -> S.theme_light; MiniThemeMode.SYSTEM -> S.theme_system })
        val crownSummary = if (!crownCustomEnabled) s(S.crown_summary_native) else {
            val short = s(when (crownMode) { CrownMode.STANDARD -> S.crown_mode_standard_short; CrownMode.VERTICAL_WHEEL -> S.crown_mode_wheel_short; CrownMode.ROTARY_ENCODER -> S.crown_mode_rotary_short })
            s(S.crown_summary_custom, short, crownSpeed)
        }
        val langSummary = s(when (languageTag) { "zh" -> S.lang_zh; "en" -> S.lang_en; else -> S.lang_system })
        val info = packageInfo()
        val versionSummary = s(S.about_version, info.versionName.orEmpty(), versionCodeOf(info))
        body.addView(entryRow(ui, S.section_appearance, themeSummary) { navigate(Page.SETTINGS_APPEARANCE) }, fullWidth())
        body.addView(entryRow(ui, S.section_crown, crownSummary) { navigate(Page.SETTINGS_CROWN) }, fullWidth())
        body.addView(entryRow(ui, S.section_language, langSummary) { navigate(Page.SETTINGS_LANGUAGE) }, fullWidth())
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
        if (!isDark) body.addView(caption(s(S.gradient_buttons_dark_only)), fullWidth())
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
                        showToast(s(S.copied))
                    },
                    MiniAction(s(S.close)) {},
                ),
                style = dialogStyle(),
            )
            MiniDialogSwipe.attach(d, tokens)
            dialogHost.show(d)
        }
    }

    private fun homeEntry(ui: MiniUi, iconRes: Int, titleId: Int, summaryId: Int, onClick: () -> Unit): View {
        val leadingSize = dp(20)
        val leading = ImageView(ui.context).apply {
            layoutParams = LinearLayout.LayoutParams(leadingSize, leadingSize)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(iconRes)
            imageTintList = ColorStateList.valueOf(tokens.colors.accent)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val chevronSize = dp(18)
        val chevron = ImageView(ui.context).apply {
            layoutParams = LinearLayout.LayoutParams(chevronSize, chevronSize)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(R.drawable.ic_forward)
            imageTintList = ColorStateList.valueOf(tokens.colors.muted)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        return ui.itemRow(s(titleId), s(summaryId), leading = leading, trailing = chevron) {
            MiniHaptics.tap(chevron)
            onClick()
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

    private fun showInputDialogPreview(ui: MiniUi, onSaved: (String) -> Unit) {
        val input = ui.textField(dialogLabel, s(S.dialog_input_hint))
        val errorText = text("", tokens.dimensions.captionSp, color = tokens.colors.danger).apply { visibility = View.GONE }
        val content = ui.column(tokens.dimensions.spaceXs).apply {
            addView(input, fullWidth())
            addView(errorText, fullWidth())
        }
        val d = ui.dialog(
            s(S.dialog_custom_input),
            content = content,
            actions = listOf(
                MiniAction(s(S.dialog_input_save), MiniButtonStyle.PRIMARY, dismissOnClick = false) {
                    val trimmed = input.text.toString().trim()
                    if (trimmed.isEmpty()) {
                        errorText.text = s(S.dialog_input_empty)
                        errorText.visibility = View.VISIBLE
                    } else {
                        dialogLabel = trimmed
                        onSaved(trimmed)
                        showToast(s(S.dialog_input_saved, trimmed))
                        dialogHost.dismiss()
                    }
                },
                MiniAction(s(S.cancel)) {},
            ),
            style = dialogStyle(),
        )
        MiniDialogSwipe.attach(d, tokens)
        dialogHost.show(d)
    }

    private fun showConfirmation(ui: MiniUi, title: Int, message: Int, action: Int, destructive: Boolean, confirm: () -> Unit) {
        val d = ui.confirm(s(title), s(message), s(action), s(S.cancel), destructive, dialogStyle(), confirm)
        MiniDialogSwipe.attach(d, tokens)
        dialogHost.show(d)
    }

    private fun caption(value: CharSequence) = text(value, tokens.dimensions.captionSp, color = tokens.colors.muted).apply {
        val inset = dp(tokens.dimensions.spaceMd)
        setPaddingRelative(inset, 0, inset, 0)
    }

    private fun showToast(message: CharSequence) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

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
