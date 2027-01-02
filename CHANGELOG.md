# 变更记录

## 0.2.4 - 2027-01-02

### 库层增强（`miniui-view`）

- **`SwipeBack.kt`**：
  - 为 `MiniSwipeBackLayout` 新增默认向后兼容属性 `protectEditTextOnFullScreenSwipe: Boolean = true`，允许全屏多行编辑页在无选区时使用全屏左/右滑手势（默认仍保护单行输入框与弹窗 `EditText`）。
  - 追踪 `requestDisallowInterceptTouchEvent` 状态并在 `dispatchTouchEvent()` 中对已通过受保护控件校验的水平滑动执行安全接管（补发 `ACTION_CANCEL` 清理子视图状态），解决 Android 11 / 手表 ROM 上 `EditText` 软键盘展开后拦截水平滑动（包括边缘右滑）的问题。
  - `hitsProtectedControl()` 跳过根节点自身的 `isShown` 判断以支持无窗口单元测试。
- **`SwipeBackInstrumentedTest.kt`**：新增 `swipeBackRespectsProtectEditTextFlagAndCallback()`，验证 `protectEditTextOnFullScreenSwipe` 开关、`requestDisallowInterceptTouchEvent` 接管与宿主 `isControlProtected` 选区保护。

### 演示应用（`sample`）重构

- **全新通用组件演示主页（`versionCode = 7`）**：彻底移除面向特定下游应用的「相册 / 笔记」演示内容与文案，重构为覆盖全部公开组件、模板与特性的通用框架演示中心：
  - **基础组件**：按钮与图标（主/渐变/次/危险/禁用、75% 图标、`attachPressScale`、`MiniHaptics`）、选择与滑块（原生 `switchRow` 重入保护对照、`motionSwitchRow`、`seekRow` 默认与偏移区间 `RangeInfo`、`radioGroup` 含 `-1` 重置、`textField`）、列表与媒体卡（`row` 长按、`itemRow` 前后插槽、抽象几何 `MiniMediaCard` 与 `MiniLayout.columns()` 实时视口信息）。
  - **页面与弹窗**：状态与切换（`EMPTY` / `LOADING` / `ERROR` + `MiniTransitions.swapContent()`）、弹窗与确认框（`CARD`/`FULLSCREEN`、`confirm`、`dialog` 异步校验与 `MiniDialogSwipe`）、操作页模板（`ui.actionPage()` 居中无标题与带标题滚动双模式）。
  - **动效与交互**：转场与手势（`enterFadeSlide`、`attachPressScale` 及 `SeekBar`/`HorizontalScrollView`/`EditText` 受保护控件区）、表冠诊断（实时展示 `CrownDiagnostics.describe(event)`，退出即静默）。
  - **系统与变量**：设计变量可视化（12 语义色 + Hex、深色渐变、排版阶梯、尺寸与 `MiniMotion` 契约）与渐进式设置中心。
- **构建产物**：无 ABI 分包，`MiniUI-v0.2.4.apk`（88,421 B，R8 签名 Release），`miniui-0.2.4-maven.zip`（244,790 B）。

## 0.2.3 - 2027-01-02

- **代码与资源精简**：
  - `miniui-view`：移除 20 处 `by lazy`（避免生成匿名 lambda 与 `SynchronizedLazyImpl`）、合并 `buildDialog` 重复分支、复用 `MiniWindowBars`、用纯整数 `lerpColor` 替代 `ArgbEvaluator`，并启用 `-Xno-call-assertions -Xno-param-assertions -Xno-receiver-assertions`。
  - `sample`：将 `ic_launcher_monochrome.xml` 移至 `res/drawable-v26/`（消除 API 23 兜底 PNG），移除重复 `drawable/ic_launcher.xml`，构建期将非清单双语文案打包为压缩资产 `assets/s.bin`，紧凑化 `CoverArt` 矢量场景数据，排除 `kotlin/**` 与 `LineNumberTable`，启用 R8 `-repackageclasses '' -allowaccessmodification -mergeinterfacesaggressively`。
- **发布规范**：明确“如无必要，不再提供 ABI 分包；APK 文件命名形如 `MiniPic-v0.2.0.apk`（如有分包则为 `MiniPic-v0.2.0-armeabi-v7a.apk`）”，演示包发布名统一为 `MiniUI-v<tag>.apk`。

## 0.2.2-Beta - 2027-01-01

### 库层共性增强

- **`BackDispatch.kt`**：新增 `MiniHomeExit.finishWithoutTransition(activity, removeTask: Boolean)` 二进制兼容重载，支持根页滑出或主动退出时调用 `finishAndRemoveTask()` 同步移除最近任务卡片，避免空任务驻留。
- **`SwipeBack.kt`**：新增 `MiniDialogSwipe.attach(dialog, tokens, fullScreenSwipeEnabled, hapticFeedback)`，复用 `MiniSwipeBackLayout` 与 `MiniTransitions.settle` 为 `MiniUi.dialog()` / `MiniUi.confirm()` 提供统一右滑关闭（自动避开 `EditText`、`SeekBar`、`MiniSeekRow` 与 `HorizontalScrollView`）。
- **`values-v29/styles.xml`**：为 `MiniUiWindowTranslucent`、`MiniUiWindowTranslucentLight`、`MiniUiDarkWidgets`、`MiniUiLightWidgets` 补齐 `android:forceDarkAllowed="false"`，统一防御 OEM Force Dark 反色污染。

### 演示应用（`sample`）升级

- **包名与图标**：`applicationId` 由 `mini.ui.sample` 变更为 `mini.ui`（保留 `namespace` 与 Kotlin 包名），`versionCode` 由 `5` 升至 `6`；启用 `icon` 分支新 XML 自适应应用图标（含 API 23–25 矢量回退）并移除旧 `sample_launcher.xml`。
- **渐进式披露设置页与零网络更新检查**：设置页重构为「外观 / 表冠与交互 / 语言 / 内容与预览 / 关于与更新 / 恢复默认」二级结构，接入 `MiniThemeMode`、`MiniThemeHelper.wrapLocaleContext()` / `wrapWidgetContext()`、`CrownMode` 三模式切换、`MiniDialogSwipe.attach()`、`MiniHaptics.tap()` 及无网 `ACTION_VIEW` 检查更新（无浏览器时弹窗提供地址复制）。
- **生命周期与内存治理**：补充 `onStop()` 与 `onTrimMemory()` 清理非当前缓存页面与挂起拖拽；根页退出与左滑返回桌面调用 `MiniHomeExit.finishWithoutTransition(this, removeTask = true)`。
- **Manifest 规范化**：补齐 `com.google.android.wearable.standalone`、`configChanges`、`hardwareAccelerated`、`resizeableActivity` 与 `windowSoftInputMode="adjustResize"`。

## 0.2.1 - 2027-01-01

### 全栈基础功能与预见性返回桌面

- **新增 `SwipeBack.kt`（`MiniSwipeMath`、`MiniSwipeBackCallbacks`、`MiniSwipeBackLayout`）**：提炼自 `MiniPic` 与 `MiniRead` 的左缘（`24dp`）及可选全屏横滑容器，内置非对称轴锁定、`SeekBar`/`EditText`/`MiniSeekRow`/`HorizontalScrollView` 及自定义受保护控件避让、`VelocityTracker` 完整生命周期管理与双 `MiniDragFrame` 帧合并；根页面右滑搭配新增 `MiniUiWindowTranslucent`（或浅色 `MiniUiWindowTranslucentLight`）样式即可在 API 23–33 实时拖动露出系统桌面，并支持可选左缘遮罩与静默触觉反馈。
- **新增 `BackDispatch.kt`（`MiniBackDispatcher`、`MiniHomeExit`、`MiniHomePreviewMode`、`MiniBackProgressListener`）**：封装 API 33 `OnBackInvokedCallback` 动态注册/注销、API 34+ `OnBackAnimationCallback` 进度桥接与根页面系统原生预测返回桌面交还，以及 API 23–32 回退；`MiniHomeExit.finishWithoutTransition()` 避免透明窗口滑出后叠加二次退出动画。
- **新增 `WatchHost.kt`**：提供 `MiniWindowBars`（API 23–36 安全系统栏配置与 `setContentView()` 后外观更新）、`MiniDialogHost`（防叠窗与 `WindowLeaked`，联动暂停/恢复表冠）、`MiniScrollState`（安全滚动位置恢复）、`MiniThemeHelper`（`DARK`/`LIGHT`/`SYSTEM` 三态解析、`MiniUiDarkWidgets`/`MiniUiLightWidgets` 主题隔离及应用内语言 Context 包装）与 `MiniHaptics`。
- **新增可选 `MiniMotionSwitchRow`（`ui.motionSwitchRow()`）**：基于 `MiniTokens.motion` 自绘的跨 ROM 一致开关行，使用 `width > 0 && height > 0` 替代 `isLaidOut` 以兼容缓存页重挂载，保留原生 `Switch` 无障碍语义；原有 `ui.switchRow()` 保持不变。

### 表冠支持重构（重大变更）

- **移除 `CrownMode.OPPO` 与 `AXIS_HSCROLL` 无条件回退**：`CrownMode` 收敛为 `STANDARD`（读取非零 `AXIS_VSCROLL`；仅在 `SOURCE_ROTARY_ENCODER` 下读取 `AXIS_SCROLL`）、`VERTICAL_WHEEL`（仅 `AXIS_VSCROLL`）与 `ROTARY_ENCODER`（仅 `SOURCE_ROTARY_ENCODER + AXIS_SCROLL`）。
- **修正边界消费与默认起点**：无目标、未附着/不可见或 `!target.canScrollVertically(direction)` 时清空余量并返回 `false`，不再强吞边界事件；新增 `CrownDispatcher.fromPlatform()`（API 26+ 使用 `ViewConfiguration.getScaledVerticalScrollFactor()`）与 `reset()`；新增默认静默的 `CrownDiagnostics.describe(event)`。
- **重建表冠适配文档体系**：新增 `docs/crown-adaptation/`（通用旋转输入指南、OPPO Watch 3 Pro 设备指南、OWW211 Agent Profile、Coding Agent 工作流）与 `tools/crown-probe/` 无依赖探针源码；重写 `docs/design-and-integration.md` 表冠章节，废除过时描述。

### 开发规范集成与演示/构建更新

- **内置开发规范**：新增 `docs/watch-app-development-guide.md`（来源：《面向手表的应用基础开发规范》），并在 `essential_design.md`、`README.md`、`README_EN.md` 建立完整文档导航。
- **`sample` 升级**：`versionCode` 升至 `5`，新增 `smoke` 隔离验证 `buildType`（`.smoke` 包名后缀）；接入透明窗口实时返回桌面预览、`MiniSwipeBackLayout`、`MiniBackDispatcher`、`MiniWindowBars`、`MiniDialogHost`、`MiniScrollState`、`ui.motionSwitchRow()`，以及「系统默认 ScrollView（默认）」/「自定义表冠分发」对照开关与「左滑返回桌面预览」开关。
- **`consumer-check` 同步**：纳入新增公开 API 的编译与 R8 Release 验证。

## 0.2.0 - 2026-12-30

> `0.2.0-Beta` 演示包已通过人工审查验收，正式版仅移除 `-Beta` 后缀并同步文档与发布说明。

### 动效修复与语义收口

- **修正退场与切换缓动曲线**：将 `MiniTransitions.popHorizontal()`（双页水平返回）、`swapContent()` 旧视图淡出及带位移的全屏弹窗退场（`mini_dialog_fullscreen_exit.xml`）由加速型 `exitEasing` / `mini_ease_exit` 改为 `standardEasing` / 新增的 `mini_ease_standard.xml`（`0.2, 0.0, 0.0, 1.0`），消除“起步停滞、末端加速撞停”的反直觉倒放观感。纯缩小/淡出消失的卡片弹窗（`mini_dialog_card_exit.xml`）继续保留 `exitEasing` / `mini_ease_exit`。
- **保持 Token 与 Schema 完全兼容**：未修改 `MiniTokens`、`MiniMotion`、`TokenExport` 及 `miniui-tokens.json`（仍为 `schemaVersion: 2`），零新增公开 API。

### 健壮性与演示修复

- **加固水平转场打断与 Z 序**：在 `Motion.kt` 新增 `cleanupExtraChildren()`，`pushHorizontal()` 与 `popHorizontal()` 在连续打断转场时自动取消并重置残留的第三子视图、确保目标页与返回页层级正确（含零时长/禁用分支），并在 `pushHorizontal()` 收尾移除旧视图前显式 `cancel()` 并检查 `parent === container`。
- **修复 `sample` 封面切换方向**：`MainActivity.Transition` 新增 `FADE_PREV`，`moveAlbum(-1)` 向左切换上一个封面时传入 `fromRight = false`；`sample` `versionCode` 升至 `4`。

### 文档与测试

- `MotionTest`：补充 `mini_ease_standard.xml` 与 `MiniTokens.Dark.motion.standardEasing` 一致性校验，以及全屏/卡片弹窗退场插值器引用断言。
- `MotionInstrumentedTest`：新增 `pushAndPopCleanStaleChildrenAndMaintainZOrder()` 验证残留视图清理复位与 Z 序修正。
- `docs/design-and-integration.md`：补充 `enterEasing`、`standardEasing`、`exitEasing` 的使用边界说明。

## 0.1.3 - 2026-12-28

> `0.1.3-Beta` 演示包已通过人工审查验收，正式版仅移除 `-Beta` 后缀并同步文档与发布说明。

### 动画集成

- **`miniui-tokens` 新增 `MiniEasing` 与 `MiniMotion`**：将手表短促交互的时长（`pageEnterMs = 200`、`pageExitMs = 155`、`minSettleMs = 45`、`dialogEnterMs = 160`、`dialogExitMs = 120`、`stateFadeMs = 140`、`pressMs = 90`、`releaseMs = 120`）、位移/透明/缩放幅度、弹窗深浅遮罩系数（`0.72f` / `0.50f`）与三次贝塞尔曲线（`Standard`、`Enter`、`Exit`）收拢为语义契约，挂载于 `MiniTokens.motion`（向后兼容默认参数）。
- **`miniui-tokens.json` 升级至 `schemaVersion: 2`**：导出新增 `motion` 节点，供跨渲染器复用。
- **`miniui-view` 新增 `Motion.kt`**：
  - 提供无状态原语 `MiniTransitions`：`isEnabled(context)`（补齐 API 23–25 的 `ANIMATOR_DURATION_SCALE` 检测）、`interpolator()`（预设惰性缓存）、`settleDuration()`、`settle()`、`enterFadeSlide()`、`pushHorizontal()` / `popHorizontal()`（纯 `translationX`，避免全屏离屏 alpha 图层）、`swapContent()`、可选的 `attachPressScale()` 与 `cancelAndReset()`。
  - 从 `MiniPic` 迁入零耦合帧合并器 `MiniDragFrame`（复用单个 `Runnable`）。
- **弹窗窗口动画**：新增 `res/interpolator/mini_ease_{enter,exit}.xml`、`res/anim/mini_dialog_{card,fullscreen}_{enter,exit}.xml`（`shareInterpolator="true"`）与 `MiniUiDialogCardAnim` / `MiniUiDialogFullscreenAnim` 样式；由 WindowManager 合成器驱动，保证遮罩同步与 `dialog.dismiss()` 100% 同步（零 `WindowLeaked` 风险），并通过 JVM 测试校验 XML 与 `MiniTokens.Dark.motion` 一致。

### 模板集成与 UI/UX 优化

- **通用样板**：新增 `MiniAction`、`MiniPageScaffold` 及 `ui.column()`、`ui.scroll()`、`ui.scrollPage()`、`ui.actionPage()`、`ui.sectionHeader()`、`ui.textField()`、`ui.itemRow()`（支持 `leading`/`trailing` 插槽，原 `row()` 签名保持不变）。
- **通用弹窗外壳 `ui.dialog()`**：抽离 `DialogSafeContainer`（补充系统栏/刘海 Insets 消费并保留 IME 避让）、遮罩与 `SOFT_INPUT_ADJUST_RESIZE` 配置，支持 `dismissOnClick = false` 异步校验场景；`confirm()` 改为复用同一构建逻辑并保持原有层级与防双击保护。
- **`header()` 优化**：默认 `maxLines = 2` 与省略号截断，并新增可选 `onTitleClick` 参数（启用时自动挂载按压水波纹反馈与最小触控高度）。
- **`textField()` 与浅色兼容**：采用与 `CARD` 弹窗取消按钮同阶的纯色底面与 `2dp` 焦点环，API 29+ 显式着色光标，并在 `consumer-check` 深色平台宿主下纳入 `MiniTokens.Light` 的输入/选择/弹窗覆盖验证。

### 性能优化

- 新增 `MiniUiPalette`：在 `MiniUi` 实例内缓存不可变 `ColorStateList` 与按基础字族映射的粗体 `Typeface`，在 `MiniSwitchRow`、`MiniSeekRow`、`MiniRadioGroup`、`MiniMediaCard`、`button()`、`row()` 等控件间复用。
- 新增零绘制 `GapDrawable` 供 `ui.column()` 的 `SHOW_DIVIDER_MIDDLE` 复用，消除每项外边距对象与分隔绘制开销。
- 优化 `MiniGradientDrawable.draw()`（原点无偏移时跳过 `canvas.save/translate/restore`）及 `MiniPage` 的 `SYSTEM_BAR_TYPES` 常量数组复用。

### 演示与测试

- `sample` 迁移至 `ui.column()`、`ui.sectionHeader()` 与 `MiniTransitions`（推入/滑出/轻滑入），设置页新增「页面转场动画」开关与「自定义输入弹窗」预览；`versionCode` 升至 `3`。
- 扩充 `MiniTokensTest`（`schemaVersion: 2` 与动效边界校验）、新增 `MotionTest`（收尾时长与 XML 参数一致性）、`MotionInstrumentedTest` 及 `MiniUiInstrumentedTest` 模板/弹窗测试。

## 0.1.2 - 2026-12-28

### 弹窗重制

- `MiniUi.confirm()`：彻底移除 `0.1.1` 在弹窗卡片与按钮上添加的 `1dp` `outline` 描边，以及 `interactionBackground()` 中不再使用的 `outlineColor` 分支，回归「现代、扁平、简洁、最少图层」原则。
- 默认样式 **`MiniConfirmStyle.CARD`**（方案 A-1）：无描边 `surface` 圆角卡片 + `FLAG_DIM_BEHIND` 系统合成器遮罩（深色 `0.72f`、浅色 `0.50f`）；常规确认用 `accent` 实底 + `onAccent` 文字，危险确认用 `danger` 实底 + `onAccent` 文字，取消用由 `neutralRipple` 与 `surface` 合成的升阶纯色底（`compositeOver`）+ `onSurface` 文字，不改变 `miniui-tokens.json` 既有 12 个角色。
- 新增备选样式 **`MiniConfirmStyle.FULLSCREEN`**（方案 B）：全屏不透明 `background` 确认页（复用 `MiniPage` 安全区与 Insets 处理，并安全同步状态栏/导航栏图标对比），清除遮罩，内部按钮与普通页面 100% 一致。
- `sample` 设置页新增「全屏确认弹窗」开关（支持中英文与持久化），方便在真机同时审查两种弹窗风格 × 深浅主题 × 常规/危险操作。
- 扩充 `MiniTokensTest` 对比度校验与 `MiniUiInstrumentedTest` 对两种弹窗样式的自动化断言。

### 工具链与依赖更新（T2）

- 核查 `MiniPic` 与 `MiniRead` 的 `Elementary_Design.md` 后确认 T2 仍满足 `minSdk 23`（Android 6.0）、`targetSdk 30`、`armeabi-v7a` / `arm64-v8a` 与轻量化目标，已升级至最新稳定工具链：
  - Android Gradle Plugin `8.1.0` → **`9.5.3`**（启用 Built-in Kotlin，移除 `org.jetbrains.kotlin.android` 插件）
  - Gradle Wrapper `8.13` → **`9.9.4`**（修复多项安全公告，更新官方 SHA-256 校验值）
  - Kotlin `1.9.20` → **`2.5.0`**（迁移至 `compilerOptions`，字节码目标保持 `JVM_1_8`，运行时环境最低 JDK 17）
  - `compileSdk` `35` → **`36`**（`minSdk 23` 不变，`consumer-check/platform` `targetSdk 30` 不变）
  - `androidx.test:runner` `1.6.2` → **`1.7.0`**，`androidx.test.ext:junit` `1.2.1` → **`1.3.0`**
  - `consumer-check`：`com.google.android.material:material` `1.12.0` → **`1.14.0`**，`androidx.recyclerview:recyclerview` `1.3.2` → **`1.4.0`**
  - `miniui-tokens` 与 `miniui-view` 继续保持**零第三方运行时依赖**。
- **下游升级提示**：因本版升级至 Kotlin `2.5.0` / AGP `9.5.3`，`MiniRead` 与 `MiniPic` 后续升级接入 `0.1.2` 时需同步升级其 AGP 与 Kotlin 版本。

### 构建与发布

- `sample/build.gradle`：`versionCode` 升至 `2`，新增 `MINIUI_SIGNING_*` 环境变量驱动的 PKCS#12 发布签名及 `-PrequireReleaseSigning=true` 校验。
- `.github/workflows/ci.yml`：Actions 升级至最新主版本（`checkout@v7`、`setup-java@v6`、`setup-python@v7`、`gradle/actions@v6`、`upload-artifact@v7`），补齐 `*-Beta` 分支与 `workflow_dispatch` 触发，并在 beta/release 分支上输出经 `apksigner` 校验的签名 Release APK、Maven ZIP 与 `SHA256SUMS.txt` Artifacts。

## 0.1.1 - 2026-12-26

### 修复

- `MiniUi.confirm()`：弹窗卡片改用 `background` 色面加 `1dp` 描边，取消与危险操作按钮增加 `1dp` 轮廓描边以解决与底面 `1.0:1` 融为一体的问题；增加防双击保护；外层增加圆屏安全区容器与全宽居中窗口布局。
- `MiniSwitchRow`：新增 `notifying` 重入保护，防止宿主在 `onChange` 中同步回滚 `isChecked` 时引发递归回调或栈溢出。
- `MiniPage`：改用重写 `onApplyWindowInsets()` 以便宿主监听器委托安全区处理；同步 `setPadding()` 期间抑制递归 `requestLayout()`；API 30+ 仅扣减实际消费的 `ignoringVisibility` 边距。
- `MiniGradientDrawable`：`setAlpha()` 限制 `[0, 255]` 并按比例保留自定义描边色透明度；重写 `getAlpha()`；`gradientLine()` 校验有限角度。
- `CrownDispatcher`：以 `WeakReference` 持有 `target` 降低泄漏风险，新增 `CrownDispatcher.fromDp()` 辅助方法，完善 KDoc 说明。
- `MiniSwitchRow` / `MiniSeekRow` / `MiniMediaCard`：改善禁用态滑块与轨道区分度，为 `MiniSeekRow` 补充领域值 `RangeInfo` 无障碍代理，禁用 `MiniMediaCard` 时降低封面透明度。
- `MiniTokens` / `TokenExport`：为 `MiniGradient` 与 `MiniDimensions` 增加构造参数校验，导出逻辑显式使用 `linkedMapOf` 并校验有限浮点数。
- `sample`：移除 `onMeasure()` 中增删子视图的写法（改到 `onSizeChanged` + `post`）；在 `onDestroy()` 关闭弹窗并解绑返回回调；修复 `ViewTreeObserver.isAlive` 检查；适配 API 30+ `WindowInsetsController` 与 API 33+ `OnBackInvokedDispatcher`；补充 `R.id.sample_note` 并修正 `R.id.sample_peer_link` 命名。

### 工程与测试

- 版本号统一收口到根 `gradle.properties` 的 `miniui.version`，并由根 `build.gradle`、`consumer-check` 与 `tools/package-maven.py` 共享。
- `gradle/wrapper/gradle-wrapper.properties` 补充 `distributionSha256Sum` 校验值。
- `tools/package-maven.py` 仅打包目标版本产物与元数据，输出可复现 ZIP 并生成 `SHA256SUMS.txt`。
- `tools/benchmark-watch.py` 移除对设备端小数 `sleep` 的依赖，新增 `--swipes`、`--light`、`--check-budgets`，修复 `device.txt` 换行并增加预热。
- `consumer-check` 覆盖全部公开控件、增加 R8 `release` 构建验证，并在 `material` 宿主提供真实的 `RecyclerView` + `MiniMediaCard` 复用示例。
- 扩充 JVM、Android instrumentation 与 Python 工具单元测试；新增 GitHub Actions CI、`.editorconfig`、`CONTRIBUTING.md`、`README_EN.md` 与 Issue 模板。
- 新增中文《核心设计目标与初心》，统一手表优先、性能可测、深色优先和跨渲染器 Token 设计原则。

### 真机复测与手表界面改进

- 修复 Android 11 上演示冷启动时过早读取 `window.insetsController` 导致的闪退。
- 修复离散滑块无障碍 `ACTION_SET_PROGRESS` 对非零起点范围转换错误；系统栏剩余边距按类型处理，隐藏导航栏边距不再串入状态栏。
- 矩形屏 `MiniPage` 改为横向零基础边距，保留系统安全区；圆屏继续使用弧形安全留白。
- 单选圆点增加 `12dp` drawable 左内缩，并将原生按下热点边界同步到内缩后的指示器；图标按钮外形与点击区统一为 `48dp` 基准的 `75%`。
- 修正表冠微量输入测试的半像素舍入边界；增加滑块、Insets、热点与图标尺寸回归测试。

## 0.1.0 - 2026-11-28

- 首个公开版本，提供 `miniui-tokens`、`miniui-view`、`sample`、`consumer-check` 与打包/基准脚本。
