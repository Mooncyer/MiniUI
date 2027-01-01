# MiniUI

MiniUI 是为 Android 手表设计的 Kotlin 原生 View 组件库，适合在小屏上构建相册、笔记和设置。默认使用黑底与冰蓝强调色，提供完整浅色主题，内置零描边弹窗、常用页面模板与轻量动效原语。兼容 Android 6.0（API 23）及以上，不要求接入 Compose、Material 或 RecyclerView。开发或 AI 辅助改动前，请先阅读[核心设计目标与初心](essential_design.md)。

[English README](README_EN.md) · [贡献指南](CONTRIBUTING.md) · [变更记录](CHANGELOG.md)

| 深色相册 | 深色笔记 | 浅色设置 |
| --- | --- | --- |
| ![OWW211 深色相册](docs/assets/gallery-dark.png) | ![OWW211 深色笔记](docs/assets/directory-dark.png) | ![OWW211 浅色设置](docs/assets/settings-light.png) |

## 核心能力

- **语义 Tokens（`schemaVersion: 2`）**：纯 Kotlin 定义深浅配色、间距、圆角、字号、安全留白、布局断点以及自 `0.1.3` 起新增的动效契约（`MiniMotion` / `MiniEasing`），支持导出 `miniui-tokens.json` 跨渲染器复用。
- **零描边弹窗与模板**：`0.1.2` 重制为无描边 `surface` 圆角卡片（`CARD`）+ 系统合成器遮罩（深色 `0.72f`、浅色 `0.50f`）与全屏确认页（`FULLSCREEN`）；`0.1.3` 进一步抽离 `ui.dialog()`、`ui.textField()`、`ui.column()`、`ui.scroll()`、`ui.scrollPage()`、`ui.actionPage()`、`ui.sectionHeader()` 与带前后插槽的 `ui.itemRow()`，减少宿主样板代码并统一圆屏安全区、键盘避让与视觉语言。
- **轻量动效系统**：`0.1.3` 提供无状态原语 `MiniTransitions`（含 API 23–25 动画开关检测、惰性缓存 `PathInterpolator`、纯 `translationX` 水平推入/滑出、局部内容交叉淡入、可选按压微缩放及 `cancelAndReset()`）、帧合并器 `MiniDragFrame`，以及合成器驱动的弹窗窗口动画（保证 `dialog.dismiss()` 同步无泄漏）；`0.2.0` 修正双页返回、内容淡出与全屏弹窗退场的缓动语义（改用 `standardEasing` / `mini_ease_standard.xml`）并加固连续打断转场时的 Z 序与残留视图清理。
- **UI/UX 与性能基线**：`header()` 默认最多两行省略号截断并支持 `onTitleClick` 按压反馈；通过 `MiniUiPalette` 复用不可变 `ColorStateList` 与粗体 `Typeface`、零绘制 `GapDrawable`、`MiniGradientDrawable` 原点快路径与常量 Insets 数组，在保持视觉质量的同时降低对象分配与绘制负担；支持深色宿主主题下安全渲染浅色 `MiniTokens.Light`。
- **可选表冠输入**：`0.2.1` 按新规范重构 `CrownDispatcher`（移除 `OPPO` 与 `AXIS_HSCROLL` 回退，新增 `VERTICAL_WHEEL` / `ROTARY_ENCODER`、`fromPlatform()`、边界透传与 `CrownDiagnostics`），优先推荐平台默认滚动，完整资料见[表冠适配资料](docs/crown-adaptation/README.md)。
- **全栈宿主工具与预见性返回桌面**：`0.2.1` 新增 `MiniSwipeBackLayout`（左缘/全屏右滑返回 + 透明窗口实时拖动预览桌面）、`MiniBackDispatcher`（API 33 `OnBackInvokedCallback` / API 34+ `OnBackAnimationCallback`）、`MiniHomeExit`、`MiniWindowBars`、`MiniDialogHost`、`MiniScrollState`、`MiniThemeHelper`、`MiniHaptics` 与可选 `ui.motionSwitchRow()`；同步内置[手表应用基础开发规范](docs/watch-app-development-guide.md)。

## 接入

从 [GitHub 发行版](https://github.com/Mooncyer/MiniUI/releases/latest) 获取 Maven 压缩包，将解压出的 `maven/` 目录加入宿主的依赖仓库，再添加：

```groovy
dependencies { implementation 'mini.ui:miniui-view:0.2.1' }
```

建议通过 Maven 坐标接入，不要只复制单个 AAR，以免遗漏 Token 依赖。仓库配置、模板/弹窗/动效用法、`RecyclerView` 复用示例、下游迁移边界与 OPPO Watch 表冠接入见[设计与接入指南](docs/design-and-integration.md)。使用或分发前请阅读[许可证](#许可证)。

## 目录

| 目录 | 用途 |
| --- | --- |
| [`miniui-tokens/`](miniui-tokens/) | 纯 Kotlin 设计变量（配色、尺寸、排版、动效）及 JSON 导出（`schemaVersion: 2`），供其他渲染器复用 |
| [`miniui-view/`](miniui-view/) | Android 原生控件、页面与弹窗模板、安全区、轻量动效原语（含 `MiniDragFrame`）、窗口动画资源及可选表冠输入 |
| [`sample/`](sample/) | 独立手表演示，包含相册、笔记、设置、转场动效及弹窗样式/输入预览 |
| [`consumer-check/`](consumer-check/) | 独立构建，验证平台深色主题（含渲染 `MiniTokens.Light`）和 Material3 + RecyclerView 宿主从 Maven 接入（Debug 与 R8 Release） |
| [`docs/`](docs/) | 设计指南、验收数据、真机截图及[版本记录](docs/releases/v0.2.0.md) |
| [`tools/`](tools/) | 真机性能复测、Maven 打包脚本及其单元测试 |

## 从源码构建

需要 JDK 17+、Android SDK Platform 36（Build Tools 36.0.0+）和 Python 3（仅打包、测量或工具单测使用）。项目自带 Gradle 9.9.4 Wrapper（已校验 SHA-256）；Windows 命令行可用 `gradlew.bat` 替代 `./gradlew`，`python3` 可按环境替换为 `py -3` 或 `python`。

```bash
python3 -m unittest discover -s tools/tests -v
./gradlew :miniui-tokens:test :miniui-view:testDebugUnitTest :miniui-view:lintDebug :sample:lintDebug :sample:assembleRelease :miniui-view:assembleDebugAndroidTest :sample:assembleDebugAndroidTest
./gradlew :miniui-tokens:exportTokens :miniui-tokens:publishReleasePublicationToMiniUiRepository :miniui-view:publishReleasePublicationToMiniUiRepository
./gradlew -p consumer-check :platform:assembleDebug :platform:assembleRelease :platform:lintDebug :material:assembleDebug :material:assembleRelease :material:lintDebug
python3 tools/package-maven.py --apk sample/build/outputs/apk/release/sample-release.apk
```

Maven 交付包与 `SHA256SUMS.txt` 生成到 `build/`，演示 APK 生成到 `sample/build/outputs/apk/release/sample-release.apk`。版本号统一在 [`gradle.properties`](gradle.properties) 的 `miniui.version` 中维护。自 `0.1.2` 起，项目使用 AGP 9.5.3（内置 Kotlin）、Kotlin 2.5.0 与 `compileSdk 36`（字节码目标保持 `1.8`、`minSdk 23`）；下游宿主（如 `MiniRead`、`MiniPic`）升级接入 `0.1.2+` 时需同步升级至 AGP 9.x / Kotlin 2.5.0。自 `0.1.3` 起，`miniui-tokens.json` 升级至 `schemaVersion: 2`。

未设置 `MINIUI_SIGNING_*` 环境变量时，本地演示 Release APK 使用调试密钥签名；CI 在 `*-Beta`、`release/**` 分支推送或 `workflow_dispatch` 手动触发时通过 `-PrequireReleaseSigning=true` 强制使用 PKCS#12 正式签名并校验输出，再由 `publish-release.yml` 发布 GitHub Release 附件。

[验收记录](docs/verification-results.md) · [复测方法](docs/verification.md)

## 许可证

MiniUI 采用 [GNU Affero 通用公共许可证第 3 版](LICENSE)，SPDX 标识为 `AGPL-3.0-only`。许可证文件保留官方英文原文；Gradle Wrapper 等第三方文件沿用其原有许可和版权声明。

> **宿主集成提示**：`AGPL-3.0-only` 为强著佐权（copyleft）许可证。将 MiniUI 打包或链接进宿主应用并对外分发（或通过网络服务向用户提供基于修改版本的服务）时，需遵守 AGPL-3.0 的相应源码开放与许可条款；若宿主为闭源商业应用，请在接入前完成合规评估。
