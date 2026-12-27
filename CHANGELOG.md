# 变更记录

## 0.1.2-Beta - 2026-12-27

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
