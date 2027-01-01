package mini.ui

import android.annotation.TargetApi
import android.app.Activity
import android.os.Build
import android.window.BackEvent
import android.window.OnBackAnimationCallback
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher

/** 预见性返回桌面模式。 */
enum class MiniHomePreviewMode {
    /** 透明窗口实时拖动露出底层桌面（API 23–33 推荐，需搭配 `MiniUiWindowTranslucent`）。 */
    TRANSLUCENT_DRAG,
    /** 系统原生预测返回桌面（API 34+ 推荐，保持窗口不透明、零额外过度绘制）。 */
    SYSTEM_PREDICTIVE,
    /** 不启用拖动预览桌面，直接执行退出。 */
    NONE,
}

/** 可选的返回手势进度桥接（在 API 34+ 由 `OnBackAnimationCallback` 驱动）。 */
interface MiniBackProgressListener {
    fun onBackStarted() {}
    fun onBackProgressed(progress: Float, fromLeft: Boolean) {}
    fun onBackCancelled() {}
}

/**
 * API 23–36 双轨返回调度器。
 *
 * - API 33：仅在 [sync] 的 `shouldIntercept == true` 时注册 `OnBackInvokedCallback`，根页面注销交还系统。
 * - API 34+：可选桥接 `OnBackAnimationCallback` 驱动子页实时跟手返回；根页面注销以启用原生预测返回桌面。
 * - API 23–32：由宿主 `onBackPressed()` 调用 [handleLegacyBack]。
 * - `onDestroy()` 中必须调用 [unregister]。
 */
class MiniBackDispatcher(
    private val activity: Activity,
    private val onBackInvoked: () -> Unit,
    private val progressListener: MiniBackProgressListener? = null,
) {
    private var callbackObj: Any? = null
    private var registered = false

    /** 根据当前返回栈深度动态注册/注销系统回调。 */
    fun sync(shouldIntercept: Boolean) {
        if (Build.VERSION.SDK_INT < 33) return
        if (shouldIntercept == registered) return
        if (shouldIntercept) {
            val cb = callbackObj ?: createCallback().also { callbackObj = it }
            Api33Back.register(activity, cb)
            registered = true
        } else {
            unregister()
        }
    }

    /** 在 `onDestroy()` 中无条件调用，防止回调泄漏。 */
    fun unregister() {
        if (Build.VERSION.SDK_INT < 33 || !registered) return
        callbackObj?.let { Api33Back.unregister(activity, it) }
        registered = false
    }

    /** 供 API 32 及以下在 `Activity.onBackPressed()` 中复用。 */
    fun handleLegacyBack(shouldIntercept: Boolean): Boolean {
        if (!shouldIntercept) return false
        onBackInvoked()
        return true
    }

    private fun createCallback(): Any = if (Build.VERSION.SDK_INT >= 34 && progressListener != null) {
        Api34Back.create(onBackInvoked, progressListener)
    } else {
        Api33Back.create(onBackInvoked)
    }
}

@TargetApi(33)
private object Api33Back {
    fun create(onBack: () -> Unit): Any = OnBackInvokedCallback { onBack() }

    fun register(activity: Activity, callback: Any) {
        if (Build.VERSION.SDK_INT >= 33) {
            activity.onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                callback as OnBackInvokedCallback,
            )
        }
    }

    fun unregister(activity: Activity, callback: Any) {
        if (Build.VERSION.SDK_INT >= 33) {
            activity.onBackInvokedDispatcher.unregisterOnBackInvokedCallback(
                callback as OnBackInvokedCallback,
            )
        }
    }
}

@TargetApi(34)
private object Api34Back {
    fun create(onBack: () -> Unit, listener: MiniBackProgressListener): Any =
        object : OnBackAnimationCallback {
            override fun onBackStarted(backEvent: BackEvent) {
                if (Build.VERSION.SDK_INT >= 34) listener.onBackStarted()
            }

            override fun onBackProgressed(backEvent: BackEvent) {
                if (Build.VERSION.SDK_INT >= 34) {
                    listener.onBackProgressed(
                        backEvent.progress.coerceIn(0f, 1f),
                        backEvent.swipeEdge == BackEvent.EDGE_LEFT,
                    )
                }
            }

            override fun onBackCancelled() {
                listener.onBackCancelled()
            }

            override fun onBackInvoked() {
                onBack()
            }
        }
}

/** 退出至桌面与预测返回模式选择工具。 */
object MiniHomeExit {
    /**
     * 在透明窗口拖动完全滑出后关闭 Activity，避免系统再播一次退出动画导致闪烁。
     */
    fun finishWithoutTransition(activity: Activity) {
        finishWithoutTransition(activity, removeTask = false)
    }

    /**
     * 在透明窗口拖动完全滑出后关闭 Activity；[removeTask] 为 `true` 时使用
     * `finishAndRemoveTask()` 同步移除最近任务卡片，避免手表后台留存空任务。
     */
    @Suppress("DEPRECATION")
    fun finishWithoutTransition(activity: Activity, removeTask: Boolean) {
        if (activity.isFinishing) return
        if (removeTask && Build.VERSION.SDK_INT >= 21) {
            activity.finishAndRemoveTask()
        } else {
            activity.finish()
        }
        if (Build.VERSION.SDK_INT >= 34) {
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            activity.overridePendingTransition(0, 0)
        }
    }

    /** 根据当前系统版本与窗口是否透明给出推荐的预见性返回桌面模式。 */
    fun recommendedMode(windowIsTranslucent: Boolean): MiniHomePreviewMode = when {
        windowIsTranslucent -> MiniHomePreviewMode.TRANSLUCENT_DRAG
        Build.VERSION.SDK_INT >= 34 -> MiniHomePreviewMode.SYSTEM_PREDICTIVE
        else -> MiniHomePreviewMode.NONE
    }
}
