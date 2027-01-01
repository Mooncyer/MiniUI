# 面向手表的应用基础开发规范

## 1. 文档定位与设计优先级

### 1.1 定位
本规范面向**资源受限、小尺寸屏幕（典型净宽 ≤ 200dp）的 Android 智能手表原生应用**，沉淀多轮真机调试与工程迭代中验证过的通用约束与最佳实践。本文仅覆盖**基础开发规范**，不绑定任何具体业务场景或特定应用实现。

### 1.2 设计取舍优先级
当空间、性能、视觉或开发成本发生冲突时，严格按以下顺序取舍：
1. **可达性与可用性**：核心内容、关键操作与无障碍语义必须完整可达，不因屏幕小或字体放大而截断、不可点击。
2. **小屏布局与热区**：安全区正确、文字不重叠、触控目标足够大。
3. **主题可读性与非颜色提示**：深浅双主题清晰可读，状态表达不单独依赖颜色。
4. **可测量的性能与稳定性**：启动速度、滚动帧率、内存占用与包体积可控，无崩溃与泄漏。
5. **装饰性视觉与动效**：仅在前四项满足后叠加，且可随时降级或关闭。

---

## 2. 技术选型、兼容性与工程构建

### 2.1 技术栈与依赖克制
- **优先原生框架**：采用 Kotlin + 原生 Android `View` / 自定义 `Canvas` 视图，避免引入重型 UI 框架、WebView/H5 容器或非必要三方运行时依赖（如大型反射序列化库、重型网络/ORM 框架等），以控制包体积与常驻内存。
- **单版本源与依赖隔离**：在根配置中统一管理依赖与工具链版本；若引入本地归档或内部 UI 组件库，应在构建阶段执行 **SHA-256 校验**、原子解压并限制其依赖组匹配范围（`exclusiveContent`），禁止在业务仓库中直接修改共享库源码。

### 2.2 SDK 目标与 ABI 策略
- **兼容老旧手表系统**：建议 `minSdk 23`（Android 6.0），字节码目标保持 `JVM 1.8`，以覆盖存量与在售手表设备。
- **纯 Kotlin/Java 应用的 ABI 与发布命名策略**：
  - 仅在包含原生 `.so` 库且确有体积收益时才拆分 ABI；**如无必要，不再提供 ABI 分包**（纯 Kotlin/Java 应用仅发布单一通用 APK）。
  - APK 文件命名应形如 `MiniPic-v0.2.0.apk`（无分包）或 `MiniPic-v0.2.0-armeabi-v7a.apk`（如有分包）。
- **包体积与混淆**：
  - Release 启用 R8 代码压缩（`minifyEnabled true`）、资源压缩（`shrinkResources true`）及 `-repackageclasses ''` / `-allowaccessmodification` / `-mergeinterfacesaggressively` 优化。
  - 保留最小化 ProGuard 规则；个人离线工具若追求极限包体，可在 Release 中移除 `SourceFile,LineNumberTable`（仍保留 `mapping.txt` 还原类名/方法名），否则保留以便定位行号。
  - 排除无用的 `kotlin/**`、`META-INF/*.kotlin_module`、`META-INF/*.version`、`DebugProbesKt.bin` 等运行时无关资源。
  - 仅被 `mipmap-anydpi-v26/ic_launcher.xml` 引用的 `ic_launcher_monochrome.xml`（尤其含 `android:fillType="evenOdd"` 时）应放入 `res/drawable-v26/`，避免 AGP 为 API 23 生成多余的兜底 PNG。

### 2.3 Manifest 通用配置
- **独立手表应用声明**：在需要兼容 Wear OS 独立运行时声明 `com.google.android.wearable.standalone`；若确实依赖可选 Wear 共享库，再添加 `required="false"` 声明（注意：该声明**仅表达共享库可选、避免安装被拒，不是通用的表冠修复方案，也不能保证缺失运行时类调用安全**）：
  ```xml
  <meta-data
      android:name="com.google.android.wearable.standalone"
      android:value="true" />
  <!-- 仅在官方文档或实际安装/运行错误明确要求时添加 -->
  <uses-library
      android:name="com.google.android.wearable"
      android:required="false" />
  ```
- **最小权限原则**：离线功能不申请网络与多余存储权限，默认关闭不必要的数据备份（`allowBackup="false"`）。
- **窗口与配置变更**：启用 `hardwareAccelerated="true"`、`resizeableActivity="true"`、`windowSoftInputMode="adjustResize"`，并在 `configChanges` 中声明 `keyboardHidden|orientation|screenSize|smallestScreenSize|screenLayout|uiMode`，以支持深浅模式与尺寸变化时的平滑切换。
- **预测性返回**：在 API 33+ 启用 `android:enableOnBackInvokedCallback="true"`。

### 2.4 发布签名与验证隔离
- **严格签名门禁**：Release 构建默认要求有效 PKCS#12 签名配置，环境变量签名与本地属性文件严格隔离、禁止混用；CI 中将密钥解码至临时目录并设置 `chmod 600`，在 `always()` 步骤中无条件清理，产物需经过 `apksigner verify`、`aapt2 dump badging` 校验并生成 `SHA256SUMS.txt`。
- **隔离验证包名**：为真机冒烟与自动化 UI 测试提供独立 `buildType` 或构建开关（追加 `applicationIdSuffix`，隔离 `ContentProvider` authority 与本地目录），避免测试覆盖或污染正式版数据。

---

## 3. 屏幕形态、安全区与响应式布局

### 3.1 有效净宽与安全边距
- **以“净可用宽度”驱动布局**：永远基于运行时窗口宽度减去安全边距（而非硬件像素或固定屏幕尺寸）做断点判断，做好 `≤ 200dp` 极窄屏设计。
- **区分圆形与矩形表盘**：
  - **圆形表盘**：水平安全边距取 `max(基础页边距, 短边 × 14%)`，垂直安全边距取 `max(基础小间距, 短边 × 16%)`，防止四角内容被裁切。
  - **矩形表盘**：水平基础外边距可设为 `0dp`，让通栏控件直达屏幕边缘以最大化可用宽度，由控件自身内边距保护文字与图标。
- **列数与操作区降级**：
  - 仅在**非圆形屏、净宽足够（如 ≥ 176dp）且字体缩放未过大（如 `fontScale ≤ 1.3`）**时启用双列布局；圆形屏或大字体下强制退回单列。
  - 顶部标题栏仅在矩形屏且宽度充足时放置第二个行内操作图标；圆形屏或极窄/大字体下，将次要操作移入可滚动正文列表。

### 3.2 `WindowInsets` 与系统栏处理
- **API 30+ 分类型消费**：构建 `setInsetsIgnoringVisibility` 时，必须**独立查询并扣减** `statusBars()`、`navigationBars()`、`captionBar()`，切勿用合并后的联合矩形整体扣减（否则隐藏的导航栏偏移可能被误算到状态栏）。
- **保留输入法 Insets**：消费系统栏与刘海/挖孔安全区时，**必须保留 IME Insets**，确保小屏弹窗和表单中的 `adjustResize` 正常工作。
- **缓存 Insets 类型数组**：避免在高频分发中重复分配数组。
- **防止初始化崩溃**：在 Android 11（API 30）上，切勿在 `setContentView()` 完成 decor 初始化之前访问 `window.insetsController`。
- **兼容跨版本系统栏**：API 30+ 使用 `setDecorFitsSystemWindows(false)` 与 `WindowInsetsController`（显式控制深浅图标与滑动临时显示行为）；API 35 以下按需设置系统栏颜色，API 29+ 关闭系统对比度强制遮罩。

### 3.3 布局测量禁忌
- **禁止在 `onMeasure()` 中递归触发 `requestLayout()`**：若必须在 `onMeasure()` 内更新容器 padding，使用状态标记（如 `measuring`）保护并抑制重入。
- **禁止在 `onMeasure()` 中增删子视图**：动态调整网格列数或按钮布局应放到 `onSizeChanged()` 中，并通过 `post { if (isAttachedToWindow) ... }` 延后执行，避免布局期崩溃或抖动。

### 3.4 小屏控件与输入法适配
- **触控热区**：常规交互控件默认不小于 `48dp`（紧凑场景底线不低于 `32dp`），并随字体缩放自适应高度（`minHeight` + `WRAP_CONTENT`）。紧凑图标按钮的视觉与触控区按比例同步缩小（如 `75%`），不得只缩热区。
- **避免横向多选项挤压**：`~200dp` 宽度下 3 个及以上选项严禁使用横向按钮组，应改为**垂直单选组（RadioGroup）**或可横向滚动且隐藏滚动条的标签条（`HorizontalScrollView` + `OVER_SCROLL_NEVER`）。
- **弥补手表输入法缺陷**：许多手表 IME 缺少换行/退格键或视野极窄，编辑场景应在应用内提供显式辅助操作按钮（如换行按钮），并保持页面无多余常驻栏。
- **自定义 Canvas 视图**：
  - 实现**渐进式细节层次（LOD）**：缩小时自动隐藏次要标注与文字，确保全局清晰。
  - 使用**视锥裁剪**跳过屏幕外元素，矩阵/表格类视图使用 `clipRect` 实现冻结表头。
- **无障碍规范**：
  - 标题与分组头设置 `isAccessibilityHeading = true`（API 28+）。
  - 纯图标按钮提供本地化 `contentDescription`；装饰性元素设为 `IMPORTANT_FOR_ACCESSIBILITY_NO`；动态状态提示设为 `ACCESSIBILITY_LIVE_REGION_POLITE`。
  - **禁止把调试状态写入 `contentDescription`**，应使用 `View.tag`。
  - 带偏移量的 `SeekBar`（如范围 `1..8`）需在 API 24+ 重写 `performAccessibilityAction()` 将公共值减去起始偏移还原为内部 0 基准值，并在 API 30+ 拆分 `contentDescription`（标题）与 `stateDescription`（当前值）。
  - 给原生 `RadioButton` 添加 `InsetDrawable` 缩进后，必须重写 `drawableHotspotChanged()` 修正涟漪热点位置，避免水波纹偏移。

---

## 4. 表冠（旋钮）、手势与返回导航

### 4.1 表冠/旋钮（Crown / Rotary）输入规范
**不要仅凭“表冠”这一物理名称假定输入源或强行在根层拦截。** 不同设备的内核驱动、Android 输入分类、轴映射与事件分发可能不同，应遵循“先测量事实 → 优先平台默认处理 → 确有必要再自定义接管”的原则。

1. **输入链路与关键语义区分**：
   - Android 输入链路：`硬件/固件 → Linux evdev → EventHub/InputReader → InputDispatcher → 窗口与 View`。
   - 物理表冠并不一定上报 `SOURCE_ROTARY_ENCODER`（`0x00400000`）+ `AXIS_SCROLL`；部分设备（例如以 `EV_REL / REL_WHEEL` 上报的固件，如 OWW211 的 `OWW211_11_A.142` 实测样本）会被识别为 `SOURCE_MOUSE` 类（`0x00002002`）并发送 `ACTION_SCROLL` + `AXIS_VSCROLL`。
   - `source`、`action` 与 `axis` 是独立字段：`AXIS_VSCROLL`（垂直）、`AXIS_HSCROLL`（水平）和 `AXIS_SCROLL`（通用旋转）语义不同，**不能当作同一轴的无条件回退序列**（垂直页面尤其不要把 `AXIS_HSCROLL` 作为垂直轴回退值）。
2. **先采集设备事实，不固化节点编号与倍率**：
   - 调试前先运行 `adb shell getevent -lp` 与 `adb shell dumpsys input`，按设备名与能力动态发现输入节点；**严禁在代码、脚本或通用文档中固化某次枚举的节点编号（如 `eventN`）**。
   - 轴值、正负方向、事件频率与每格增量均非通用常量（可能受固件、系统加速与旋转速度影响），必须通过实机正反慢速与连续旋转测量确认；不要照抄未经校准的像素倍率。
3. **优先验证平台默认处理与指针命中稳定性**：
   - 对常规纵向页面，**优先让标准滚动容器（`ScrollView`、`ListView`、`RecyclerView` 等）按平台默认方式处理 `ACTION_SCROLL`**；若默认行为满足需求，不要在 Activity 根层重复消费。
   - 对指针类 `ACTION_SCROLL`，Android 会派发到**指针当前所在的窗口/View**，而非触摸焦点所在的 View。排查“不动/间歇丢事件”时，优先检查 `MotionEvent.x/y` 命中目标是否被动态变高的状态文本、顶部按钮、弹窗、悬浮层或动画挤出/替换。验证界面自身必须保持布局与命中区域稳定。
4. **仅在确有需要时集中自定义接管**：
   - 仅当平台默认行为不满足需求（如控件不响应、需映射为缩放/分页/数值调节、或多容器需明确选择活动目标）时，才在根层或统一分发层自定义接管：
     - 仅拦截 `ACTION_SCROLL`，其他 generic motion 一律交回 `super`。
     - 先读取 `AXIS_VSCROLL`；**仅在已确认设备语义为 `SOURCE_ROTARY_ENCODER` 且 `AXIS_SCROLL` 非零时**才读取通用旋转轴。
     - **确认目标存在且可沿该方向滚动并实际执行动作后才返回 `true`**；没有合适目标或已到边界时，不要无条件吞掉事件，应交由 `super` 沿正常分发路径处理，并避免与子控件双重消费。
     - 自定义换算需按目标 View 管理浮点余数累加器（防止慢转丢步），在目标切换、销毁或失焦时重置余数：
       ```kotlin
       fractionalPixels += delta * pixelsPerAxisUnit // 正负方向须实机确认
       val pixels = fractionalPixels.roundToInt()
       val direction = if ((if (pixels != 0) pixels else fractionalPixels) > 0f) 1 else -1
       if (!target.canScrollVertically(direction)) {
           fractionalPixels = 0f
           return super.dispatchGenericMotionEvent(event)
       }
       if (pixels == 0) return true // 已确认可滚，保留小数余量
       fractionalPixels -= pixels
       target.scrollBy(0, pixels)
       return true
       ```
     - API 26+ 可参考 `ViewConfiguration.getScaledVerticalScrollFactor()` 作为换算起点（旧 API 需做版本兼容），最终手感仍须实机校准。
     - 以 `WeakReference<View>` 持有目标，打开弹窗、页面重建或切换页面时及时清理目标与余量，避免误滚底层页面。
5. **物理方向与语义统一约定（顺时针 / 逆时针）**：
   - **定义**：手表表盘朝上、表冠位于手表右侧，从右侧注视表冠时所见的顺时针 / 逆时针滚动；等效表述为**面朝表盘时，从下往上滚动表冠为顺时针，从上往下滚动表冠为逆时针**。
   - **语义映射**：当使用表冠控制非典型可滚动页面、数值、缩放、翻页或事件时：
     - **顺时针**：统一代表**“增加”语义**（放大、前进、增加、变大、下一项/下一张、数值/进度上升等）；典型可滚动列表中对应向后推进（`scrollY` 增大）。
     - **逆时针**：统一代表**“减少”语义**（缩小、后退、减少、变小、上一项/上一张、数值/进度下降等）；典型可滚动列表中对应向前返回（`scrollY` 减小）。
   - **驱动符号与代码接管提示**：不同设备/ROM 上物理顺时针可能上报不同符号的 `AXIS_VSCROLL` / `AXIS_SCROLL`（须实机确认）。`CrownDispatcher` / `CrownAccumulator` 按 `pixels = -delta * pixelsPerUnit` 转换，当自定义视图通过 `scrollBy(0, dyPixels)` 接管缩放/调节时，应将**正 `dyPixels` 映射为增加/放大**，避免对 `dyPixels` 再次取反导致方向颠倒。
6. **可缩放页面的交互与锚点规范**：
   - **表冠滚动缩放**（推荐的可选支持）：缩放锚点为**屏幕中心**；顺时针放大、逆时针缩小。
   - **双击滑动缩放**（一般情况下都应支持）：缩放锚点为**双击的第二次按压触点**；使用 `scaledTouchSlop` 与纯双击消歧，并在 `onScaleBegin` / `ACTION_POINTER_UP` / `ACTION_CANCEL` 时取消双击态。
   - **双指捏合 / 扩张缩放**（一般情况下都应支持）：缩放锚点为**两个触点的连线中点**。
   - **双击复位**（一般情况下都应支持）：缩放后纯双击平滑复位至未缩放状态（尊重系统动画开关与应用级动效开关）。
7. **性能、验证口径与证据边界**：
   - **禁止**在正式版本的表冠高频回调中逐条打印日志；调试日志应覆盖 `actionMasked`、`source`、`device.id/name`、`AXIS_VSCROLL`/`AXIS_SCROLL`/`AXIS_HSCROLL`、`x/y` 与滚动位置。
   - **区分五类计数指标**：raw evdev 事件数、Android `ACTION_SCROLL` 数、目标控件回调数、`handled` 返回值与实际滚动位置变化数，不可混为一谈。
   - `adb shell input roll` 属于合成输入路径，**不等价于**实体表冠旋转；最终验收必须包含实体正/反慢速与连续旋转、边界测试、目标切换、休眠唤醒及 `logcat -b crash` 检查。
   - 可选共享库声明（`<uses-library android:required="false" />`）**不是**通用表冠修复方案；若遇到类缺失或异常崩溃，应保存完整堆栈独立排查。
   - **证据边界**：旋转滚动的结论不能自动推导至表冠按压、双击、长按、系统快捷键、震动阻尼或其他固件/设备型号，未测范围需单独验证。

### 4.2 手势冲突隔离、实时跟手预览与预见性返回桌面
- **术语约定**：左滑指手指从左向右滑（返回上级 / 退出应用），右滑指手指从右向左滑（进入设置 / 操作页）。
- **预见性返回桌面严格边界**：采用透明窗口主题时，**当且仅当该次左滑手势的作用是退出应用时**才允许露出底层桌面；其余所有应用内左滑返回与右滑前进均**不得**露出桌面。
- **全方向实时跟手预览**：应用内所有左滑返回与右滑前进手势都必须通过 `resolveBackPreview()` / `resolveForwardPreview()` 提供真实目标页面做实时跟手预览（预览构建必须保持无副作用，不得在拖动中途改写导航栈、当前页状态或触发草稿保存/状态变更）；同时框架 `MiniSwipeBackLayout` 默认为 `IN_APP_BACK` / `FORWARD` 垫入不透明 `tokens.colors.background` 底板（`showInAppBackdrop = true`），防止内存回收导致缓存缺失时闪现桌面；`MiniDialogSwipe` 显式设为 `false` 以保留弹窗暗化背景。
- **回调安全契约**：右滑提交必须使用 `onSwipeForwardCommitted(dragOffsetX, previewView, outgoingView)` 显式提供的 `outgoingView`（禁止在框架已把 `previewView` 加入顶层后再读取 `getChildAt(childCount - 1)`）；取消回弹时通过 `onSwipeCancelled()` 立即清理宿主暂存的预览状态。
- **边缘滑动返回与控件保护**：
  - 手表常无物理返回键，可在左侧边缘（如 `24dp`）或全屏空白区支持滑动返回。
  - 劫持 `ACTION_MOVE` 前必须检查：**触摸点不在 `SeekBar`/横向滑动控件内、且无正在进行的文本选择**。
  - 嵌套手势视图（如可缩放/平移画布）在 `ACTION_DOWN` 调用 `parent?.requestDisallowInterceptTouchEvent(true)`，在 `ACTION_UP`/`ACTION_CANCEL` 复位。
- **轴锁定与速度判定**：
  - 使用非对称轴锁定比例（如 `abs(dx) > abs(dy) * 1.25f`，全屏滑动可放宽至 `1.4f`）及最小 slop（`max(touchSlopPx, 18dp..22dp)`），防止斜滑误触。
  - 结合 `VelocityTracker` 实现“距离阈值或轻扫速度触发”以及“反向速度取消”，并**确保在 `ACTION_UP`、`ACTION_CANCEL`、`onDetachedFromWindow` 中回收 `VelocityTracker`**。
- **双指缩放与双击滑动消歧**：
  - 缩放进行中（`scaleDetector.isInProgress`）跳过单指平移与 fling。
  - 用 `scaledTouchSlop` 区分纯双击（复位缩放）与双击后上下滑（以第二击点为锚点平滑指数缩放），并在 `onScaleBegin`、`ACTION_POINTER_UP`、`ACTION_CANCEL` 时取消双击态。
- **“先平移、到边再翻页”状态机**：放大内容在边缘处才把剩余拖拽量转入翻页偏移；反向拖动时先收拢邻页预览再恢复内容平移。

### 4.3 双版本返回键与触觉反馈
- **API 33+ 与旧版双轨适配**：API 33+ 仅在返回栈非空（或当前页面确实需要拦截返回）时动态注册 `OnBackInvokedCallback`，根页面及时注销以交还系统退出；API 32 及以下回退 `onBackPressed()`。`onDestroy()` 中必须注销回调。
- **静默触觉反馈**：优先使用 `performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)` 提供轻触确认，避免引入音频依赖打扰佩戴场景。

---

## 5. 视觉主题、深色模式与弹窗

### 5.1 OLED 深色优先与独立浅色主题
- **默认纯黑背景**：OLED 手表默认以纯黑（`#000000`）作为底色以降低功耗与边框割裂感。
- **独立设计浅色主题**：浅色模式必须配置完整的语义色板（如 `#F5F7FA` / `#FFFFFF`），严禁简单颜色反转。
- **对比度校验**：自定义语义色、徽章与前背景组合应通过自动化单元测试校验，满足 WCAG AA 对比度 `>= 4.5:1`。

### 5.2 防 OEM / 系统 Force Dark 污染
手表与定制 ROM 常在深色模式下强行反色或篡改控件色彩，必须多层防御：
1. 在 `values-night` 声明独立 Night 主题；
2. API 29+ 在主题与代码中显式设置 `isForceDarkAllowed = false` / `android:forceDarkAllowed="false"`；
3. 按需显式为 `Switch`、`RadioButton`、`SeekBar`、`ProgressBar` 及 `EditText` 光标（API 29+ `textCursorDrawable`）着色，防止宿主主题色渗透；
4. 共享或组合的 `RippleDrawable` 挂载前必须调用 `mutate()`；
5. **应用内手动覆盖主题时（如深色应用跑在浅色系统上）**：用 `ContextThemeWrapper(context, AppTheme.DarkWidgets / LightWidgets)` 包裹 UI 创建，确保原生文本选择手柄、ActionMode 等系统浮层与当前应用主题一致。

### 5.3 弹窗设计规范
- **无描边扁平卡片或全屏确认**：小尺寸 OLED 屏上应避免硬边框描边叠加视觉噪音。推荐使用：
  - **扁平卡片弹窗**：`surface` 纯色圆角背景 + `WindowManager` 合成器 dim 遮罩（深色约 `0.72f`、浅色约 `0.50f`）；取消按钮可通过中性涟漪色与表面色合成获得柔和阶梯填充。
  - **全屏弹窗**：适合内容较多或极小圆形屏，采用页面底色并清除 dim 标志，复用常规安全区。
- **状态与生命周期安全**：
  - 必须传入 `Activity Context`（禁止 `Application Context`）。
  - 单例跟踪当前 `activeDialog`，弹窗展示前先关闭旧弹窗；`onDestroy()` 中先置空监听再关闭，杜绝 `WindowLeaked`。
  - 增加**防连击标记**（`actionHandled`），支持异步校验后再手动关闭（`dismissOnClick = false`）。
  - **防止回调重入**：对受控 `Switch`、`RadioGroup`、`SeekBar` 等控件，以 `programmatic` / `notifying` / `handlingInput` 标志隔离代码赋值与用户交互，防止在回调内同步回滚状态导致无限递归或栈溢出；重写 `setEnabled()` 时注意基类构造函数可能先于子类成员初始化调用（先检查子视图是否已就绪）。

---

## 6. 动效与视图切换

### 6.1 合成器属性优先与系统开关兼容
- **仅动画化合成器属性**：使用 `alpha`、`translationX/Y`、`scaleX/Y`，严禁在动画帧中触发 `requestLayout()`。全屏水平推拉切换优先使用**纯 `translationX`**，避免手表 GPU 分配昂贵的离屏 alpha 图层。
- **尊重系统动画开关**：API 26+ 使用 `ValueAnimator.areAnimatorsEnabled()`，API 23–25 回退读取 `Settings.Global.ANIMATOR_DURATION_SCALE != 0f`；当动画被禁用或剩余位移 `< 0.5px` 时立即落位并同步触发结束回调。
- **应用级动效开关**：提供关闭动效的选项，方便老旧设备或偏好极速响应的用户。

### 6.2 缓动曲线语义与打断防御
- **区分缓动语义**：加速退场曲线（`exitEasing`）仅用于**原地缩小/淡出的悬浮卡片**；全屏水平推拉、内容淡出切换或全屏弹窗平移退场应使用标准曲线（`standardEasing`），防止出现“起步迟滞、末尾骤停”的割裂感。
- **快速连续操作与 Z 序加固**：
  - 启动新切换前清理残留的多余子视图（`cancelAndReset()` 并移除）。
  - 显式调用 `bringToFront()` 修正 Z 序；移除退出视图前先 `cancel()` 动画并校验 `parent === container`。
  - 即使目标视图为空，也必须触发结束回调，避免状态机挂死。
- **弹窗窗口动画**：通过 `setWindowAnimations()` XML（`shareInterpolator="true"`）交由合成器执行，使背景遮罩同步渐变且 `dismiss()` 保持同步；建议通过单元测试校验 XML 曲线参数与代码 token 一致。

### 6.3 高频拖拽与跨 ROM 动效一致性
- **拖拽帧合并**：高频 `ACTION_MOVE` 位移更新通过 `postOnAnimation` + 复用的单个 `Runnable` 合并执行，避免拖拽期产生 GC 抖动；detach/destroy 时取消挂起任务。
- **缓存/重挂载视图禁用 `isLaidOut`**：AOSP 在视图 detach 时会清除 `PFLAG3_IS_LAID_OUT`，重新 attach 缓存页面时未必重跑子视图 `layout()`，导致动效判断静默失效。在自定义动画控件中应改用 **`view.width > 0 && view.height > 0`** 判断是否已完成布局。
- **跨 ROM 一致性**：原生 `Switch` 在不同手表 ROM 上动画表现差异大，核心交互控件可考虑基于统一 motion token（时长、缓动、颜色插值）自绘并保留原有无障碍类名语义。
- **错峰执行重操作**：冷启动、权限授予、状态恢复与主题切换使用**无动画切换（`NONE`）**；沉浸式状态栏切换、软键盘弹出、重型网格重建均应**延迟到转场动画 `onEnd` 后**执行。

---

## 7. 性能、内存、渲染与有界 I/O

### 7.1 渲染与零分配原则
- **零空闲重绘**：禁止后台无意义循环刷新；静态矢量/图表绘制一次后保持静止。
- **帧率无关滚动**：统一使用 `OverScroller` + `postOnAnimation`，基于真实时间物理曲线驱动，确保 60Hz/90Hz/120Hz 手表手感一致。
- **热路径零分配**：
  - `onDraw()` 内禁止创建对象（提前复用 `Paint`、`RectF`、颜色/样式缓存及预解析字符串）。
  - 缓存不可变 `ColorStateList` 与 `Typeface`；使用零绘制间隔 Drawable（`GapDrawable`）替代逐项 margin 对象。
  - 自定义 `Drawable.draw()` 在 `bounds.left == 0 && bounds.top == 0` 时跳过 `canvas.save()/translate()/restore()`，尺寸未变时缓存 `Shader`。
- **控制过度绘制**：避免在全局背景上多层堆叠不透明卡片背景或边框，优先用留白建立层级。

### 7.2 内存预算、大图与位图治理
- **有界缓存与 `OOM` 降级**：缩略图、预览图等均使用明确上限的 `LruCache`；解码过程捕获 `OutOfMemoryError` 并触发内存压力回调主动驱逐非关键缓存。
- **分块/区域解码**：先读元数据/尺寸，再按需降采样或使用区域解码（`BitmapRegionDecoder`）加适度 overscan，限制单次解码总像素上限。
- **禁止在 UI/切页时同步调用 `Bitmap.recycle()`**：避免与 RenderThread 产生 use-after-recycle 竞态崩溃，依赖有界缓存与 GC 回收。
- **注意 API 28+ 硬件位图内存对齐开销**：对于邻页拖拽预览等低预算小图，可显式指定 `ImageDecoder.ALLOCATOR_SOFTWARE` 并限制字节上限，避免对齐膨胀导致掉帧或超额。
- **可取消加载**：离屏或快速翻页时取消已无意义的 `Future`/解码任务。

### 7.3 有界 I/O 与大内容处理
- **禁止将大文件/长内容一次性读入主线程或单个视图**：采用**滑动窗口分块读取**（如 ~12 KiB 一窗，尽量在换行或自然边界截断）或增量状态传递（跨页传递上下文状态，避免每页从头重扫）。
- **句柄复用与编码边界防御**：复用单个 `RandomAccessFile` 并同步加锁；在多字节编码（如 UTF-8）按字节定位时，限制回退步数（最多 3 字节）并检测异常连续字节，防止遇到非 UTF-8/二进制内容时退化为单字节翻页。
- **容器内大资源按需导出**：在极低内存手表上，非必要时避免在进程内同时解码大量内嵌大图，可通过轻量只读 `ContentProvider` 按需导出至外部查看器。

### 7.4 异步调度、视图复用与性能基准
- **区分线程池生命周期**：
  - 数据加载/解析任务绑定页面或仓库生命周期，回调前校验 `isFinishing || isDestroyed` 与**单调递增代际令牌（generation token）**，丢弃过期异步结果。
  - **重要文件写入/移动/删除任务**使用进程级单线程 `ExecutorService`，防止主题切换或 Activity 重建导致写操作中断损坏数据。
- **支持 detach 后复用的视图**：临时跳转到二级操作页会触发 `onDetachedFromWindow()`。应区分“暂离挂起”（保留绘图状态但停止 `Animatable`、动画器、fling 与 `VelocityTracker`）与“彻底销毁”（`release()`），避免返回时白屏闪烁或重复解码。`RecyclerView` 回收时在 `onViewRecycled` 中取消挂起请求并重置过渡动画状态（`cancelAndReset`）。
- **与原生同内容基线对比基准测试**：真机交替多轮采集帧耗时、jank 率与 PSS 内存，取中位数并设定明确预算（例如 P95 帧耗时涨幅、jank 增量、PSS 增量），诚实记录采样样本量不足带来的误差，避免在 adb 测试脚本中依赖设备端小数 `sleep`。

---

## 8. 状态管理、存储安全与国际化

### 8.1 轻量状态管理与防抖持久化
- **视图不是真相来源**：由宿主 Activity/Controller 持有状态、页面返回栈与各页滚动位置。
- **滚动位置恢复**：为动态重建的 `ScrollView` 设置 `isSaveEnabled = false` 防止框架 ID 冲突；通过一次性 `OnPreDrawListener`（检查 `viewTreeObserver.isAlive` 及当前视图引用一致）恢复滚动位置。
- **防止 `TransactionTooLargeException`**：`onSaveInstanceState` 仅存轻量导航、筛选、查询词与有限的数值（校验 `isFinite()`），大草稿或长列表数据落盘至私有缓存。
- **防抖 + 关键边界强刷**：高频滚动/进度保存做防抖（如 `350ms`），但在跳转外部 Intent、切换页面、进入操作页或 `onSaveInstanceState` 前必须同步强刷。

### 8.2 持久化一致性与跨版本存储
- **原子写入**：缓存/配置持久化统一采用“写临时文件 `<file>.tmp` → `fd.sync()` → 原子 `renameTo(target)`”模式，失败时清理临时文件，防止断电/崩溃截断文件。
- **时间戳精度容差**：比较 MediaStore（秒级）与文件系统（毫秒级）修改时间时，允许 `< 1000ms` 的容差。
- **跨版本存储权限**：Android 6–10 按需声明 `READ_EXTERNAL_STORAGE`（`maxSdkVersion="32"`）、`WRITE_EXTERNAL_STORAGE`（`maxSdkVersion="29"`）及 `requestLegacyExternalStorage="true"`；Android 11+ 按业务需要处理 `MANAGE_EXTERNAL_STORAGE`。
- **健壮的 `ACTION_VIEW` Intent Filter**：同时覆盖（1）无扩展名的 `content://` MIME 类型，（2）常见文本/媒体后缀，以及（3）多段点号的文件名匹配（Android 的 `pathPattern` 不是完整正则，如 `.*\.ext`、`.*\..*\.ext`）。
- **复合键与迁移策略**：拼接存储键时使用 `\u0000` 等安全分隔符；重命名/移动文件时**原子迁移全部静态与动态关联键**并清理旧键；仅覆盖文件内容时，只重置进度键而保留元数据键（如置顶时间、最近打开时间）。
- **路径恢复容错**：进度/书签记录同时保存路径与索引，优先按路径匹配，文件变动时退回受界约束的索引。

### 8.3 本地文件与数据安全
- **净化不可信 `_display_name`**：剥离 `/`、`\`、控制字符及非法文件名字符，拒绝 `.`、`..` 与系统保留名（如 `.nomedia`），限制 UTF-8 字节长度，使用 `createNewFile()` 原子生成唯一名。
- **防路径遍历与私有目录泄露**：执行文件操作或 `ContentProvider` 访问前校验 `canonicalFile` 位于允许目录内；拒绝带非空 authority 或指向应用私有目录的 `file://` URI；删除媒体严格校验 `MediaStore` ID 格式。
- **保护系统与顶层公共目录**：禁止重命名/删除 `Android/`（含 `data`/`obb`）及顶层公共目录（`DCIM`、`Pictures`、`Download` 等），递归删除前验证直接子项归属且不跟随符号链接。
- **目录扫描防死循环**：限制最大递归深度（如 `32`），维护 `canonicalPath` 的 `visited` 集合防符号链接环，跳过 `Android/data` 与 `Android/obb`，缓存 `.nomedia` 检查结果。
- **原子替换与防覆盖**：涉及重命名/隐藏/转移时，优先使用 `O_CREAT | O_EXCL | O_NOFOLLOW` 预占目标并校验 inode 状态，失败仅清理自身预占文件，防止静默覆盖现有文件或悬空符号链接。
- **临时缓存清理时机**：外部打开文件或导出图片产生的临时缓存，仅在 **`isFinishing` 或冷启动**时清理，**严禁在 `onPause`/`onStop` 中清理**，以免外部应用尚未读取文件就被删除。

### 8.4 国际化与离线数据质量
- **应用内语言切换**：在 `attachBaseContext` 中通过 `createConfigurationContext(config)` 应用持久化语言设置，切换后调用 `recreate()`；保持默认资源与英文等翻译资源键名同步，定期清理无用键。
- **数据完整性回归测试**：对于内置静态 JSON/资源数据，编写 JVM 单元测试直接校验字段完整性、唯一性、多语言缺失与已知历史脏数据回归。

---

## 9. 发布与代码审查清单（Checklist）

- [ ] **小屏与表盘**：已在 `≤ 200dp` 矩形屏与圆形屏验证安全区，无裁切、无重叠、大字体（`fontScale > 1.3`）已降级单列。
- [ ] **表冠与返回**：已确认目标设备的 `source`/`action`/`axis` 且未固化节点编号，优先验证平台默认滚动与命中区域稳定，未把不同轴当无条件回退；最终通过实体正/反慢速与连续旋转验收，弹窗期间不误滚底层；API 33+ 返回回调随返回栈动态注册/注销。
- [ ] **手势隔离**：边缘返回与滑块、横向滚动、双指缩放、文本选择无冲突；`VelocityTracker` 与动画器在 detach/cancel 时正确回收。
- [ ] **主题与无障碍**：深浅双主题对比度 `>= 4.5:1`，无 Force Dark 反色污染，手动切换主题后系统浮层色彩一致；关键控件热区达标且无调试信息混入 `contentDescription`。
- [ ] **动效卫生**：仅动画化合成器属性，尊重系统动画关闭开关；快速打断无残影/Z 序错乱；缓存复用视图未使用 `isLaidOut` 作为动效门控。
- [ ] **内存与 I/O**：无主线程大文件/大图读取，无同步 `Bitmap.recycle()`，热路径零分配，关键文件写入走原子流程与进程级线程池。
- [ ] **安全与生命周期**：外部文件名与路径已做 `canonicalFile` 校验，临时缓存不在 `onPause`/`onStop` 删除，所有弹窗与异步回调均已校验 `isFinishing || isDestroyed`。
- [ ] **构建与验证**：Release 启用 R8 与资源压缩，签名校验与隔离测试包名可用，真机基准测试未出现明显帧耗时或内存回退。

---

## 关联文档

- [核心设计目标与初心](../essential_design.md)：MiniUI 的产品初心与设计取舍纲领
- [设计与接入指南](design-and-integration.md)：MiniUI 组件、动效、左滑返回桌面与表冠 API 用法
- [表冠适配资料索引](crown-adaptation/README.md)：通用旋转输入指南、OWW211 设备档案与 Coding Agent 工作流
