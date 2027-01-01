# 设计规范与接入

## 颜色和轮廓

| 角色 | 深色 | 浅色 |
| --- | --- | --- |
| 页面底色 / 控件色面 | `#000000` / `#1C1F22` | `#F5F7FA` / `#FFFFFF` |
| 主文 / 次文 | `#F1F4F7` / `#ADB7C1` | `#192027` / `#53606D` |
| 强调色 / 强调色上文字 | `#A1C4FD` / `#15223A` | `#2456A1` / `#FFFFFF` |
| 必要边界 / 危险文字 | `#64717E` / `#FFB4AB` | `#74808F` / `#9E2926` |

默认主按钮用实色。若深色页面只有一个主操作，可用 `useGradient = true` 打开 `linear-gradient(120deg, #A1C4FD 0%, #C2E9FB 100%)`；浅色自动回落为实色深蓝。列表行、开关、填充区与封面不用渐变。不为每行加描边：分区靠留白，功能边界仅用于状态识别，选中配合原生选中语义。压下反馈限制在控件内，无阴影和模糊；危险操作使用明确动词并先确认。代码中的 `MiniTokens.Dark` 和 `MiniTokens.Light` 是唯一配色定义。

矩形屏 `MiniPage` 横向基础留白为 0dp，满宽控件可延伸到屏幕边缘；文案与图标仍由各控件保持内部留白。圆屏以短边的 14% 和 16% 作为水平和纵向基础安全留白；系统栏/刘海安全区始终保留。常用间隔 4/8/12dp，普通控件 12dp 圆角，封面 14dp。标题、正文、次文分别用 20/14/12sp；常规交互入口至少 48dp，高度随大字号增长。图标按钮按反馈将整体按钮和点击区一并缩至原触控基准的 75%（48dp 基准下约 36dp）。宽度与字体缩放取当前应用窗口，而不是由硬件像素猜测；`MiniLayout.columns` 只接收减去安全区后的净宽。圆角矩形在净宽 ≥176dp 且字体缩放 ≤1.3 时可用双列，圆屏和放大字用单列。窗口流向与阅读器沉浸模式均由宿主管理。

## 添加依赖

先从 [GitHub 发行版](https://github.com/Mooncyer/MiniUI/releases/latest) 下载并解压 Maven 交付包，或按[构建步骤](../README.md#从源码构建)生成本地仓库。把仓库添加到宿主的 `settings.gradle`，路径按实际解压位置填写：

```groovy
dependencyResolutionManagement {
    repositories {
        maven {
            url = uri('../miniui-0.2.1/maven')
            content { includeGroup('mini.ui') }
        }
        google()
        mavenCentral()
    }
}
```

```groovy
dependencies { implementation 'mini.ui:miniui-view:0.2.1' }
```

默认无主题依赖：MiniRead 可以保留平台 `Theme.Material.NoActionBar`，MiniPic 保留 Material3 与 RecyclerView。在边到边页面用 `ui.page()` 或 `ui.scrollPage()` 作为满窗口容器，避免宿主和 MiniUI 同时处理相同系统栏；已有自己的安全区或沉浸式页面时，直接复用控件即可。测试宿主见 [ConsumerActivity.kt](../consumer-check/src/main/kotlin/mini/ui/consumercheck/ConsumerActivity.kt)。

```kotlin
val ui = MiniUi(this, if (lightTheme) MiniTokens.Light else MiniTokens.Dark)
val scaffold = ui.scrollPage(getString(R.string.settings))
scaffold.body.apply {
    addView(ui.sectionHeader(getString(R.string.appearance)))
    addView(ui.switchRow(getString(R.string.enable_feature), enabled) { enabled = it })
    addView(ui.button(getString(R.string.import_action), useGradient = true) { openImporter() })
}
setContentView(scaffold.page)
```

`MiniUi` 还提供图标按钮、带长按动作的列表行、带前置/后置插槽的 `itemRow`、带数值的离散滑块、单选组、可重复绑定封面卡、无描边输入框 `textField`、分区标题 `sectionHeader`、空态/加载/错误态、通用弹窗 `dialog()` 与确认框 `confirm()`。`column()`、`scroll()`、`scrollPage()` 与 `actionPage()` 可直接替代宿主侧重复的行间距与脚手架样板；`header()` 默认最多两行并省略号截断，支持可选 `onTitleClick` 按压水波纹反馈（建议重要返回/退出操作同时提供明确的 `leadingAction` 图标）。

按钮图标必须提供本地化描述。`dialog()` / `confirm()` 必须使用 Activity（或带窗口令牌的界面）Context，不可传入 Application Context，并内建圆屏安全区、系统栏/刘海 Insets（保留 IME 给 `SOFT_INPUT_ADJUST_RESIZE`）、窗口入退场动画（`MiniUiDialogCardAnim` / `MiniUiDialogFullscreenAnim`，由合成器驱动且保证 `dismiss()` 同步无 `WindowLeaked`）；默认 `MiniConfirmStyle.CARD` 采用无描边 `surface` 圆角卡片、WindowManager 系统遮罩（深色 `0.72f`、浅色 `0.50f`）与升阶纯色底取消按钮（由 `neutralRipple` 与 `surface` 合成）；备选 `MiniConfirmStyle.FULLSCREEN` 采用全屏不透明 `background` 确认页（复用 `MiniPage` 安全区与 Insets 处理），按钮样式与普通页面完全一致。`dialog()` 中若某个 `MiniAction` 设置 `dismissOnClick = false`，可在异步校验成功后由宿主手动调用 `dialog.dismiss()`。

在深色 Activity 主题下渲染 `MiniTokens.Light` 时，`MiniUI` 已对 `Switch`、`RadioButton`、`SeekBar`、`ProgressBar` 与 `textField`（含 API 29+ 光标着色）显式指定语义色；若页面直接挂载于 `ui.page()` 内，请勿在滚动子视图上重复铺设不透明 `background` 色面，避免多余过度绘制。`MiniPage` 重写 `onApplyWindowInsets()`，若宿主需监听输入法（IME）边距，可在自定义监听器内回调 `view.onApplyWindowInsets(insets)` 以保留安全区处理。

## 动效规范与原语

`MiniTokens.motion` 统一收拢时长、偏移、缩放、透明度、弹窗遮罩系数与三次贝塞尔缓动曲线（`MiniEasing.Standard` / `Enter` / `Exit`）。`miniui-view` 的 `MiniTransitions` 仅操作合成层属性（`alpha`、`translationX/Y`、`scaleX/Y`），不触发 `requestLayout()`，并遵守以下红线：

- **自动降级**：`MiniTransitions.isEnabled(context)` 在 API 26+ 使用 `ValueAnimator.areAnimatorsEnabled()`，在 API 23–25 读取 `Settings.Global.ANIMATOR_DURATION_SCALE != 0f`；关闭动画或位移 `< 0.5px` 时立即落位并同步执行 `onEnd`。
- **整页转场避免离屏 alpha**：导航推进/返回优先使用 `pushHorizontal()` / `popHorizontal()`（纯 `translationX`）；`enterFadeSlide()` 适合单页轻量替换；`swapContent()` 用于状态切换淡入；`attachPressScale()` 为可选按压微缩放原语（默认不启用）。
- **缓动语义边界**：`enterEasing` 用于页面推入与轻量进场；`standardEasing` 用于 `popHorizontal()` 双页返回、`swapContent()` 淡出与淡入，以及带位移的全屏弹窗退场（`mini_dialog_fullscreen_exit.xml`）；`exitEasing`（加速曲线）仅保留给纯缩小/淡出消失的浮层（如 `mini_dialog_card_exit.xml`），避免双页返回或位移动画出现起步停滞与末端撞停。
- **回收重置**：在 `RecyclerView.onViewRecycled` 或转场打断时调用 `MiniTransitions.cancelAndReset(view)` 清除挂起动画与偏移残留。
- **跟手帧合并**：使用 `MiniDragFrame` 将高频触摸样本合并到 VSync 帧（复用单个 `Runnable`），并在视图销毁或分离时调用 `cancel()`。
- **宿主迁移边界**：`MiniRead`（`mountPage()`、`renameDialog`、`scrollPage`/`addRow`）与 `MiniPic`（`animateSlideInFromX`/`animateReturnToAlbums`、`DragFrame`、`showMiniDialog`、`scrollPage`/`asRow`、可点击标题反馈）可迁入上述原语与模板；强绑定业务的 `PhotoView` 翻页动画、`MangaView` `OverScroller`、页面栈与缓存逻辑仍保留在宿主，仅消费 `MiniTokens.motion` 的时长与曲线。

组件不拉取、解码或缓存封面，在 `RecyclerView.ViewHolder` 中创建一次封面卡，绑定时更新图像、标题和回调，回收时按宿主图像管线取消旧请求（完整可编译示例见 [MediaListHost.kt](../consumer-check/src/material/kotlin/mini/ui/consumercheck/MediaListHost.kt)）：

```kotlin
class MediaCardAdapter(private val ui: MiniUi) : RecyclerView.Adapter<MediaCardAdapter.Holder>() {
    class Holder(val card: MiniMediaCard) : RecyclerView.ViewHolder(card)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder =
        Holder(ui.mediaCard().apply {
            layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        holder.card.bind(item.title, placeholder) { open(item) }
        imageLoader.load(item.uri) { drawable -> holder.card.bind(item.title, drawable) { open(item) } }
    }

    override fun onViewRecycled(holder: Holder) {
        imageLoader.cancel(holder.card)
        holder.card.bind("", null, null)
    }
}
```

主题切换时重新创建组件并恢复宿主状态；不要让 View 成为设置值的唯一来源。程序绑定不应被当作用户变化。操作文案、文件读写、导航、权限、阅读分页和看图缩放仍由 MiniPic / MiniRead 各自实现。

## 左滑返回与预见性返回桌面

手表端常无物理返回键，MiniUI `0.2.1` 起内置 `MiniSwipeBackLayout`、`MiniBackDispatcher` 与 `MiniHomeExit`，覆盖应用内子页滑动返回与**根页面右滑实时预览桌面**：

1. **透明窗口实时预览桌面（API 23–33 主方案，亦可在 API 34+ 显式启用）**：
   - 将宿主 Activity 主题继承自 `MiniUiWindowTranslucent`（或浅色 `MiniUiWindowTranslucentLight`），其设置 `windowIsTranslucent="true"`、`windowBackground="@android:color/transparent"`。
   - **重要约束**：API 26+ 使用透明窗口时请勿在 Manifest 锁定 `screenOrientation`。
   - 保持 `MiniSwipeBackLayout` 背景透明，由各子页面自身绘制不透明 `tokens.colors.background`。根页面右滑时，`MiniSwipeBackLayout` 平移根视图露出后方真实桌面；松手达阈值或满足轻扫速度后平滑滑出至 `width`，再回调 `MiniHomeExit.finishWithoutTransition(activity)` 避免叠加系统二次退出动画。
2. **系统预测返回模式（API 34+ 推荐）**：
   - 不使用透明窗口（零额外过度绘制），根页面调用 `backDispatcher.sync(shouldIntercept = false)` 注销回调，交由 Android 14+ 系统原生驱动预测返回桌面；子页面注册 `OnBackAnimationCallback` 桥接 `MiniBackProgressListener` 实时驱动页内预览。

```kotlin
val swipeRoot = MiniSwipeBackLayout(this, tokens).apply {
    fullScreenSwipeEnabled = true
    callbacks = object : MiniSwipeBackCallbacks {
        override fun canSwipeBack(): Boolean = hasBackStack()
        override fun resolveBackPreview(): View? = cachedPreviousPage()
        override fun onSwipeBackCommitted(dragOffsetX: Float, previewView: View?) {
            navigateBack(dragOffsetX)
        }
        override fun canSwipeToHome(): Boolean = !hasBackStack()
        override fun onSwipeToHomeCommitted(dragOffsetX: Float) {
            MiniHomeExit.finishWithoutTransition(this@MainActivity)
        }
    }
}
```

## 宿主全栈工具

- **`MiniWindowBars`**：封装 API 23–36 透明系统栏、对比度遮罩关闭与 `setContentView()` 后的安全外观更新（规避 Android 11 过早读取 `window.insetsController` 崩溃）。
- **`MiniDialogHost`**：单实例管理 `activeDialog`，展示前关闭旧窗、销毁时先置空监听防止 `WindowLeaked`，并通过 `onActiveChanged` 回调自动暂停/恢复表冠分发。
- **`MiniScrollState`**：动态重建 `ScrollView` 时设置 `isSaveEnabled = false` 并以一次性 `OnPreDrawListener` 安全恢复滚动位置。
- **`MiniThemeHelper`**：提供 `MiniThemeMode`（`DARK` / `LIGHT` / `SYSTEM`）、`wrapWidgetContext()`（搭配 `MiniUiDarkWidgets` / `MiniUiLightWidgets` 保持文本选择手柄与 ActionMode 主题一致）及 `wrapLocaleContext()`（应用内语言切换）。
- **`ui.motionSwitchRow()`**：基于 `MiniTokens.motion` 自绘的可选开关行，保证跨 ROM 动效一致并保留原生 `Switch` 无障碍语义；原 `ui.switchRow()` 保持不变。
- **`MiniHaptics.tap(view)`**：静默 `VIRTUAL_KEY` 轻触反馈。

## 表冠适配（旋钮 / Rotary）

**先测事实 → 优先平台默认滚动 → 确有需要再自定义接管。** 完整指南、OWW211 实测档案与 Coding Agent 工作流见 [表冠适配资料索引](crown-adaptation/README.md)。

1. **不要凭“表冠”名称假定输入源**：部分设备（如 OWW211 `OWW211_11_A.142` 的 `pixart_pat9125`）以 `EV_REL / REL_WHEEL` 上报，Android 归类为 `SOURCE_MOUSE (0x2002)` + `ACTION_SCROLL` + `AXIS_VSCROLL`，而非 `SOURCE_ROTARY_ENCODER + AXIS_SCROLL`。
2. **优先使用标准滚动容器默认处理**：对常规纵向 `ScrollView` / `RecyclerView`，先保持指针命中区域稳定（避免动态高度状态文本挤出目标）并验证平台默认滚动；若满足需求，不要在 Activity 根层重复消费。
3. **确需自定义接管时使用重构后的 `CrownDispatcher`**：

```kotlin
// 方式一：参考平台默认滚轮因子（API 26+ 使用 getScaledVerticalScrollFactor）
private val crown = CrownDispatcher.fromPlatform(this, CrownMode.STANDARD)
// 方式二：按 dp 或实测倍率作为起步值（最终手感须在真机校准）
// private val crown = CrownDispatcher.fromDp(CrownMode.VERTICAL_WHEEL, this, dpPerUnit = 1f)

override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean =
    crown.dispatch(event) || super.dispatchGenericMotionEvent(event)
```

自 `0.2.1` 起，`CrownMode.OPPO` 已移除，改为：

- `CrownMode.STANDARD`：读取非零有限 `AXIS_VSCROLL`；仅在 `isFromSource(SOURCE_ROTARY_ENCODER)` 时读取 `AXIS_SCROLL`；**绝不回退 `AXIS_HSCROLL`**。
- `CrownMode.VERTICAL_WHEEL`：仅读取 `AXIS_VSCROLL`。
- `CrownMode.ROTARY_ENCODER`：仅在 `SOURCE_ROTARY_ENCODER` 下读取 `AXIS_SCROLL`。

边界与消费规则：无目标、目标已分离/不可见或 `!target.canScrollVertically(direction)` 时**清空余量并返回 `false`**，不再无条件吞掉边界事件。仅当目标仍可沿该方向滚动且处于子像素累积阶段时保留余量并返回 `true`。调试排查可使用 `CrownDiagnostics.describe(event)`（默认不打印任何日志）；**不要在正式构建中逐条输出高频表冠日志，也不要在代码或脚本中固化 Linux `eventN` 节点编号。** 库不注入 `<uses-library android:required="false" />` 或任何权限；最终验收须使用实体表冠正/反慢速与连续旋转（`adb shell input roll` 不等价）。

### 物理表冠方向语义与可缩放页面约定

- **顺时针 / 逆时针定义**：表盘朝上、表冠在右侧，从右侧注视表冠时的顺/逆时针；等效于**面朝表盘时，从下往上滚为顺时针、从上往下滚为逆时针**。
- **语义约定**：顺时针代表**放大、前进、增加、变大**等“增加”语义（如 `scrollY` 增大、数值加、百分比加、下一页）；逆时针代表**缩小、后退、减少、变小**等“减少”语义（如 `scrollY` 减小、数值减、百分比减、上一页）。通过 `CrownDispatcher` 自定义接管 `scrollBy(0, dyPixels)` 时，正 `dyPixels` 对应增加/放大，切勿重复取反。
- **可缩放页面规范**：表冠滚动缩放（推荐可选，锚点：**屏幕中心**）、双击滑动缩放（一般应支持，锚点：**第二次按压触点**）、双指捏合/扩张缩放（一般应支持，锚点：**两触点连线中点**）、双击复位（一般应支持，纯双击平滑复位至未缩放状态）。详见 [watch-app-development-guide.md §4.1](watch-app-development-guide.md)。

## 适配新渲染器

自 `0.1.3` 起，生成的 JSON 使用 `schemaVersion: 2` 与 `#AARRGGBB` 字符串，尺寸按 `dimensionsDp`、`textSp`、`safeMarginPercent` 分组，动效契约位于 `motion`（包含 `durationsMs`、`offsetsDp`、`alpha`、`scale`、`dialogDim` 与 `easings`）。冰蓝渐变是 CSS 顺时针角度，两端偏移为 0 和 1。Flutter、Compose 等可直接映射语义色、尺寸和动效曲线，不复制 Android View 源码；保留按下、焦点、选中和禁用状态的行为，以平台原生实现触控与无障碍。设计参考：[Wear OS 色彩角色](https://developer.android.com/design/ui/wear/guides/styles/color/roles-tokens?hl=zh-cn)和[触控目标](https://developer.android.com/design/ui/wear/guides/m2-5/components/buttons?hl=zh-cn)。
