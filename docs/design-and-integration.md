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
            url = uri('../miniui-0.1.2-Beta/maven')
            content { includeGroup('mini.ui') }
        }
        google()
        mavenCentral()
    }
}
```

```groovy
dependencies { implementation 'mini.ui:miniui-view:0.1.2-Beta' }
```

默认无主题依赖：MiniRead 可以保留平台 `Theme.Material.NoActionBar`，MiniPic 保留 Material3 与 RecyclerView。在边到边页面用 `ui.page()` 作为满窗口容器，避免宿主和 MiniUI 同时处理相同系统栏；已有自己的安全区或沉浸式页面时，直接复用控件即可。测试宿主见 [ConsumerActivity.kt](../consumer-check/src/main/kotlin/mini/ui/consumercheck/ConsumerActivity.kt)。

```kotlin
val ui = MiniUi(this, if (lightTheme) MiniTokens.Light else MiniTokens.Dark)
val page = ui.page()
val content = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    addView(ui.header(getString(R.string.settings)))
    addView(ui.switchRow(getString(R.string.enable_feature), enabled) { enabled = it })
    addView(ui.button(getString(R.string.import_action), useGradient = true) { openImporter() })
}
page.addView(ScrollView(this).apply { isFillViewport = true; addView(content) })
setContentView(page)
```

`MiniUi` 还提供图标按钮、带长按动作的列表行、带数值的离散滑块、单选组、可重复绑定封面卡、空态/加载/错误态、确认框。按钮图标必须提供本地化描述。`confirm()` 必须使用 Activity（或带窗口令牌的界面）Context，不可传入 Application Context，并对确认按钮做了防双击保护；默认 `MiniConfirmStyle.CARD` 采用无描边 `surface` 圆角卡片、WindowManager 系统遮罩（深色 `0.72f`、浅色 `0.50f`）、实色危险/确认按钮与升阶纯色取消按钮（由 `neutralRipple` 与 `surface` 合成）；备选 `MiniConfirmStyle.FULLSCREEN` 采用全屏不透明 `background` 确认页（复用 `MiniPage` 安全区与 Insets 处理），按钮样式与普通页面完全一致。`MiniPage` 重写 `onApplyWindowInsets()`，若宿主需监听输入法（IME）边距，可在自定义监听器内回调 `view.onApplyWindowInsets(insets)` 以保留安全区处理。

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

## OPPO Watch 表冠

```kotlin
private val crown = CrownDispatcher(CrownMode.OPPO, pixelsPerUnit = 4f)
// 如需按 dp 而非裸像素校准灵敏度，可使用：
// private val crown = CrownDispatcher.fromDp(CrownMode.OPPO, context, dpPerUnit = 2f)

// 挂载或切换页面时，将 target 指向当前可滚动的 View。
// 不再处理表冠事件时，将 target 设为 null。
override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
    if (crown.dispatch(event)) return true
    return super.dispatchGenericMotionEvent(event)
}
```

OWW211 的表冠底层上报 `REL_WHEEL`，需在 Activity 默认分派前读取 `ACTION_SCROLL`。`OPPO` 模式取 `VSCROLL → SCROLL → HSCROLL` 的首个非零有限值并统一映射为纵向 `scrollBy(0, pixels)`（兼容部分手表固件把旋钮映射为横向轴的情况），不强制 `SOURCE_ROTARY_ENCODER`；在通用设备上默认用 `STANDARD`，要求 `SOURCE_ROTARY_ENCODER` 与 `AXIS_SCROLL`，注意 **`STANDARD` 仅在 API 26+ 生效（API 23–25 下始终返回 `false`）**。

不要在整个应用永久启用兼容拦截：只注册当前明确需要滚动的目标（适用于 `ScrollView` / `RecyclerView` 等响应 `scrollBy(0, y)` 的视图，**不适用于 `ListView`**），`OPPO` 模式也可能看到鼠标滚轮事件。`CrownDispatcher` 内部以弱引用持有 `target` 以降低泄漏风险，但离开页面或弹窗遮挡时仍应主动将 `target` 设为 `null` 以防误滚。建议在自定义阅读/看图手势之前决定由谁处理当前页面；同一输入只由一处消费。

当有效事件交给当前已附着、可见的目标时，即使增量还不足一像素或已经滚到边缘也会消费，避免进入不兼容的 WearVision 路径。切换目标和灵敏度会清空累计值。`pixelsPerUnit = 4f` 单位为物理像素，仅是样例起点，不是设备校准常量；跨 DPI 可改用 `CrownDispatcher.fromDp()`。库不注入 `uses-library` 或任何权限；宿主可选声明 `com.google.android.wearable` 不能替代输入拦截。机械旋钮必须在真机验收，`adb shell input roll` 不是等效输入。

## 适配新渲染器

生成的 JSON 使用 `schemaVersion: 1` 与 `#AARRGGBB` 字符串，尺寸按 `dimensionsDp`、`textSp`、`safeMarginPercent` 分组。冰蓝渐变是 CSS 顺时针角度，两端偏移为 0 和 1。Flutter、Compose 等可直接映射语义色和尺寸，不复制 Android View 源码；保留按下、焦点、选中和禁用状态的行为，以平台原生实现触控与无障碍。设计参考：[Wear OS 色彩角色](https://developer.android.com/design/ui/wear/guides/styles/color/roles-tokens?hl=zh-cn)和[触控目标](https://developer.android.com/design/ui/wear/guides/m2-5/components/buttons?hl=zh-cn)。
