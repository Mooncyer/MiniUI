package mini.ui

import android.app.Dialog
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.view.ContextThemeWrapper
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewTreeObserver
import android.view.Window
import android.view.WindowInsetsController
import android.widget.ScrollView
import java.util.Locale

/** 通用三态主题选项；持久化键由宿主管理。 */
enum class MiniThemeMode(val prefValue: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromPref(value: String?, default: MiniThemeMode = DARK): MiniThemeMode =
            entries.firstOrNull { it.prefValue == value } ?: default
    }
}

/** 主题解析、控件主题隔离与语言 Context 包装助手。 */
object MiniThemeHelper {
    fun isSystemNight(configuration: Configuration): Boolean =
        (configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    fun resolveDark(mode: MiniThemeMode, configuration: Configuration): Boolean = when (mode) {
        MiniThemeMode.DARK -> true
        MiniThemeMode.LIGHT -> false
        MiniThemeMode.SYSTEM -> isSystemNight(configuration)
    }

    fun tokensFor(mode: MiniThemeMode, configuration: Configuration): MiniTokens =
        if (resolveDark(mode, configuration)) MiniTokens.Dark else MiniTokens.Light

    /**
     * 在应用内手动覆盖深浅主题时包装 Context，确保文本选择手柄、ActionMode 等系统浮层色彩一致。
     */
    fun wrapWidgetContext(context: Context, isDark: Boolean): Context = ContextThemeWrapper(
        context,
        if (isDark) R.style.MiniUiDarkWidgets else R.style.MiniUiLightWidgets,
    )

    /**
     * 供 `Activity.attachBaseContext()` 实现应用内语言切换；传入空或 `system` 返回原 Context。
     */
    fun wrapLocaleContext(base: Context, languageTag: String?): Context {
        if (languageTag.isNullOrBlank() || languageTag.equals("system", ignoreCase = true)) {
            return base
        }
        val locale = Locale.forLanguageTag(languageTag)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}

/** 跨版本系统栏与边到边配置工具（兼容 API 23–36，规避 Android 11 初始化顺序崩溃）。 */
object MiniWindowBars {
    @Suppress("DEPRECATION")
    fun configure(window: Window, isDark: Boolean) {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
        } else {
            var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            if (!isDark) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            if (!isDark && Build.VERSION.SDK_INT >= 26) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            window.decorView.systemUiVisibility = flags
        }
        if (Build.VERSION.SDK_INT < 35) {
            window.statusBarColor = Color.TRANSPARENT
            window.navigationBarColor = Color.TRANSPARENT
        }
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
    }

    /**
     * 必须在 `setContentView()` 完成 DecorView 初始化后再调用，避免部分 Android 11 设备 NPE 闪退。
     */
    fun updateAppearance(window: Window, isDark: Boolean) {
        if (Build.VERSION.SDK_INT < 30) return
        val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        window.insetsController?.setSystemBarsAppearance(if (!isDark) mask else 0, mask)
    }
}

/**
 * 弹窗生命周期托管器：防重复叠窗、防 `WindowLeaked`，并可联动暂停/恢复表冠分发。
 */
class MiniDialogHost(private val onActiveChanged: ((Boolean) -> Unit)? = null) {
    var activeDialog: Dialog? = null
        private set

    val isShowing: Boolean get() = activeDialog?.isShowing == true

    fun show(dialog: Dialog) {
        dismiss()
        activeDialog = dialog
        onActiveChanged?.invoke(true)
        dialog.setOnDismissListener {
            if (activeDialog === dialog) {
                activeDialog = null
                onActiveChanged?.invoke(false)
            }
        }
        dialog.show()
    }

    fun dismiss() {
        val current = activeDialog ?: return
        activeDialog = null
        current.setOnDismissListener(null)
        if (current.isShowing) try { current.dismiss() } catch (_: Exception) {}
        onActiveChanged?.invoke(false)
    }

    /** 在 `Activity.onDestroy()` 中调用，彻底清理窗口引用。 */
    fun release() {
        dismiss()
    }
}

/** 安全恢复动态重建 `ScrollView` 的滚动位置（规避框架 ID 冲突与 `ViewTreeObserver` 失效）。 */
object MiniScrollState {
    fun restore(scroll: ScrollView, targetY: Int, isCurrent: () -> Boolean = { true }) {
        scroll.isSaveEnabled = false
        if (targetY <= 0) return
        val observer = scroll.viewTreeObserver
        observer.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val currentObserver = scroll.viewTreeObserver
                when {
                    currentObserver.isAlive -> currentObserver.removeOnPreDrawListener(this)
                    observer.isAlive -> observer.removeOnPreDrawListener(this)
                }
                if (isCurrent()) scroll.scrollTo(0, targetY)
                return true
            }
        })
    }
}

/** 静默触觉反馈辅助（避免引入音频依赖打扰佩戴场景）。 */
object MiniHaptics {
    fun tap(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
}
