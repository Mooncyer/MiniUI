# MiniUI

[![CI](https://github.com/Mooncyer/MiniUI/actions/workflows/ci.yml/badge.svg)](https://github.com/Mooncyer/MiniUI/actions/workflows/ci.yml)
[![License: AGPL-3.0-only](https://img.shields.io/badge/License-AGPL--3.0--only-blue.svg)](LICENSE)
[![Latest release](https://img.shields.io/github/v/release/Mooncyer/MiniUI?display_name=tag)](https://github.com/Mooncyer/MiniUI/releases)

MiniUI 是为 Android 手表设计的 Kotlin 原生 View 组件库与全栈基础框架，适合在小屏上构建图库、笔记、工具与设置。默认采用 OLED 纯黑底色与冰蓝强调色，提供完整浅色主题、零描边弹窗、页面模板、轻量动效原语、预见性返回桌面与可选表冠输入。兼容 Android 6.0（API 23）及以上，不要求接入 Compose、Material 或 RecyclerView。

[English README](README_EN.md) · [核心设计目标与初心](essential_design.md) · [设计与接入指南](docs/design-and-integration.md) · [手表应用基础开发规范](docs/watch-app-development-guide.md) · [变更记录](CHANGELOG.md)

| 深色相册 | 深色笔记 | 浅色设置 |
| --- | --- | --- |
| ![OWW211 深色相册](docs/assets/gallery-dark.png) | ![OWW211 深色笔记](docs/assets/directory-dark.png) | ![OWW211 浅色设置](docs/assets/settings-light.png) |

## 核心特性

- **语义 Tokens（`schemaVersion: 2`）**：纯 Kotlin 定义深浅配色、间距、圆角、字号、安全留白、布局断点及动效契约（`MiniMotion` / `MiniEasing`），支持导出 `miniui-tokens.json` 跨渲染器复用。
- **零描边弹窗与页面模板**：提供无描边圆角卡片弹窗（`CARD`）与全屏确认页（`FULLSCREEN`），内置 `ui.dialog()`、`ui.textField()`、`ui.column()`、`ui.scroll()`、`ui.scrollPage()`、`ui.actionPage()`、`ui.sectionHeader()` 与前后插槽 `ui.itemRow()`；`0.2.2-Beta` 新增 `MiniDialogSwipe.attach()` 统一弹窗右滑关闭。
- **轻量动效与渲染基线**：`MiniTransitions` 仅驱动合成层属性并尊重系统动画开关；`MiniDragFrame` 合并高频拖拽帧；`MiniUiPalette`、`GapDrawable` 与 `MiniGradientDrawable` 快路径降低绘制与对象分配成本。
- **全栈宿主工具与预见性返回桌面**：内置 `MiniSwipeBackLayout`、`MiniBackDispatcher`（API 33 `OnBackInvokedCallback` / API 34+ `OnBackAnimationCallback`）、`MiniHomeExit`（`0.2.2-Beta` 新增 `removeTask = true` 重载同步移除空任务）、`MiniWindowBars`、`MiniDialogHost`、`MiniScrollState`、`MiniThemeHelper`、`MiniHaptics` 与 `ui.motionSwitchRow()`；`values-v29/styles.xml` 为透明窗口及深浅控件主题统一声明 `forceDarkAllowed="false"`。
- **可选表冠输入**：`CrownDispatcher` 收敛为 `STANDARD`、`VERTICAL_WHEEL` 与 `ROTARY_ENCODER` 三种模式（已移除 `CrownMode.OPPO` 与 `AXIS_HSCROLL` 无条件回退），边界不强吞事件；推荐优先使用标准滚动容器默认行为，详见[表冠适配资料](docs/crown-adaptation/README.md)。
- **演示应用升级（`0.2.2-Beta`）**：`sample` 包名调整为 `mini.ui`（`versionCode=6`），换用新 XML 自适应图标，设置页采用渐进式披露二级结构并整合无网 `ACTION_VIEW` 检查更新、`onStop()`/`onTrimMemory()` 缓存治理与 `finishAndRemoveTask()` 退出清理。

## 下载与安装

从 [GitHub 发行版](https://github.com/Mooncyer/MiniUI/releases/latest) 获取 Maven 归档包 `miniui-0.2.3-Beta-maven.zip` 或演示 APK `MiniUI-v0.2.3-Beta.apk` 与 `SHA256SUMS.txt`：

```groovy
dependencies { implementation 'mini.ui:miniui-view:0.2.3-Beta' }
```

请通过 Maven 坐标接入（不要仅复制单个 AAR，以免遗漏 `miniui-tokens` 依赖）。

> **发布说明**：如无必要，不再提供 ABI 分包；APK 文件命名形如 `MiniPic-v0.2.0.apk`（如有分包则为 `MiniPic-v0.2.0-armeabi-v7a.apk`）。
> **升级提示**：演示应用 `applicationId` 已由 `mini.ui.sample` 变更为 `mini.ui`，安装新演示 APK 前请视需要卸载旧版（两者可共存但配置不互通）。

## 权限与隐私

- `miniui-tokens` 与 `miniui-view` 零第三方运行时依赖、不注入任何权限或共享库声明。
- `sample` 演示应用零联网、零存储权限、零广告与零遥测；「检查更新」仅通过系统浏览器打开 Releases 页面。

## 技术栈与环境要求

| 项目 | 配置 |
| --- | --- |
| 演示应用包名 | `mini.ui`（`namespace` 与源码包名保持 `mini.ui.sample`） |
| 版本 | `0.2.3-Beta`（`sample` `versionCode=6`） |
| 最低 / 目标 / 编译 SDK | API 23 / API 35 / API 36 |
| 语言与工具链 | Kotlin `2.5.0`、AGP `9.5.3`、Gradle `9.9.4`、JDK 17+ |
| 构建脚本依赖 | Python 3（仅打包、测量与工具单测使用） |

## 从源码构建

```bash
python3 -m unittest discover -s tools/tests -v
./gradlew :miniui-tokens:test :miniui-view:testDebugUnitTest :miniui-view:lintDebug :sample:lintDebug :sample:assembleRelease :miniui-view:assembleDebugAndroidTest :sample:assembleDebugAndroidTest
./gradlew :miniui-tokens:exportTokens :miniui-tokens:publishReleasePublicationToMiniUiRepository :miniui-view:publishReleasePublicationToMiniUiRepository
./gradlew -p consumer-check :platform:assembleDebug :platform:assembleRelease :platform:lintDebug :material:assembleDebug :material:assembleRelease :material:lintDebug
python3 tools/package-maven.py --apk sample/build/outputs/apk/release/sample-release.apk
```

Windows PowerShell 可用 `gradlew.bat` 替代 `./gradlew`、`python` 替代 `python3`。未配置正式签名环境变量时，本地 Release 演示包回退调试密钥签名；CI 发布流水线启用 `-PrequireReleaseSigning=true` 强制 PKCS#12 正式签名与校验。

## 目录结构

| 目录 | 用途 |
| --- | --- |
| [`miniui-tokens/`](miniui-tokens/) | 纯 Kotlin 设计变量与 JSON 导出（`schemaVersion: 2`） |
| [`miniui-view/`](miniui-view/) | 原生控件、页面/弹窗模板、滑返与宿主工具、动效原语及表冠分发 |
| [`sample/`](sample/) | 独立手表演示应用（`mini.ui`），含双语资源与新 XML 自适应图标 |
| [`consumer-check/`](consumer-check/) | 独立平台主题与 Material3 + RecyclerView 下游接入验证（Debug / R8 Release） |
| [`docs/`](docs/) | 设计指南、基础开发规范、表冠实测档案、验收数据与版本说明 |
| [`tools/`](tools/) | Maven 可复现打包脚本、真机性能复测脚本与单元测试 |

## 许可证

采用 [GNU Affero 通用公共许可证第 3 版](LICENSE)（`AGPL-3.0-only`）。将 MiniUI 打包或链接进宿主应用并对外分发（或通过网络服务向用户提供修改版服务）时，需遵守 AGPL-3.0 条款。
