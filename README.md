# MiniUI

MiniUI 是为 Android 手表设计的 Kotlin 原生 View 组件库，适合在小屏上构建相册、笔记和设置。默认使用黑底与冰蓝强调色，提供浅色主题。兼容 Android 6.0（API 23）及以上，不要求接入 Compose、Material 或 RecyclerView。开发或 AI 辅助改动前，请先阅读[核心设计目标与初心](essential_design.md)。

[English README](README_EN.md) · [贡献指南](CONTRIBUTING.md) · [变更记录](CHANGELOG.md)

| 深色相册 | 深色笔记 | 浅色设置 |
| --- | --- | --- |
| ![OWW211 深色相册](docs/assets/gallery-dark.png) | ![OWW211 深色笔记](docs/assets/directory-dark.png) | ![OWW211 浅色设置](docs/assets/settings-light.png) |

## 接入

从 [GitHub 发行版](https://github.com/Mooncyer/MiniUI/releases/latest) 获取 Maven 压缩包，将解压出的 `maven/` 目录加入宿主的依赖仓库，再添加：

```groovy
dependencies { implementation 'mini.ui:miniui-view:0.1.2-Beta' }
```

建议通过 Maven 坐标接入，不要只复制单个 AAR，以免遗漏 Token 依赖。仓库配置、常用组件、`RecyclerView` 复用示例和 OPPO Watch 表冠接入见[设计与接入指南](docs/design-and-integration.md)。使用或分发前请阅读[许可证](#许可证)。

## 目录

| 目录 | 用途 |
| --- | --- |
| [`miniui-tokens/`](miniui-tokens/) | 纯 Kotlin 设计变量及 JSON 导出，供其他渲染器复用 |
| [`miniui-view/`](miniui-view/) | Android 原生控件、安全区及可选表冠输入 |
| [`sample/`](sample/) | 独立手表演示，包含相册、笔记和设置 |
| [`consumer-check/`](consumer-check/) | 独立构建，验证平台主题和 Material3 + RecyclerView 宿主从 Maven 接入（含 Debug 与 R8 Release） |
| [`docs/`](docs/) | 设计指南、验收数据、真机截图及[版本记录](docs/releases/v0.1.1.md) |
| [`tools/`](tools/) | 真机性能复测、Maven 打包脚本及其单元测试 |

## 从源码构建

需要 JDK 17+、Android SDK Platform 36（Build Tools 36.0.0+）和 Python 3（仅打包、测量或工具单测使用）。项目自带 Gradle 9.9.4 Wrapper（已校验 SHA-256）；Windows 命令行可用 `gradlew.bat` 替代 `./gradlew`，`python3` 可按环境替换为 `py -3` 或 `python`。

```bash
python3 -m unittest discover -s tools/tests -v
./gradlew :miniui-tokens:test :miniui-view:testDebugUnitTest :miniui-view:lintDebug :sample:lintDebug :sample:assembleRelease
./gradlew :miniui-tokens:exportTokens :miniui-tokens:publishReleasePublicationToMiniUiRepository :miniui-view:publishReleasePublicationToMiniUiRepository
./gradlew -p consumer-check :platform:assembleDebug :platform:assembleRelease :material:assembleDebug :material:assembleRelease
python3 tools/package-maven.py --apk sample/build/outputs/apk/release/sample-release.apk
```

Maven 交付包与 `SHA256SUMS.txt` 生成到 `build/`，演示 APK 生成到 `sample/build/outputs/apk/release/sample-release.apk`。版本号统一在 [`gradle.properties`](gradle.properties) 的 `miniui.version` 中维护。自 `0.1.2-Beta` 起，项目使用 AGP 9.5.3（内置 Kotlin）、Kotlin 2.5.0 与 `compileSdk 36`（字节码目标仍保持 `1.8`、`minSdk 23`）；下游宿主（如 `MiniRead`、`MiniPic`）升级接入时需同步升级至 AGP 9.x / Kotlin 2.5.0。未设置 `MINIUI_SIGNING_*` 环境变量时，本地演示 Release APK 使用调试密钥签名；CI 发布构建通过 `-PrequireReleaseSigning=true` 强制使用 PKCS#12 签名。

[验收记录](docs/verification-results.md) · [复测方法](docs/verification.md)

## 许可证

MiniUI 采用 [GNU Affero 通用公共许可证第 3 版](LICENSE)，SPDX 标识为 `AGPL-3.0-only`。许可证文件保留官方英文原文；Gradle Wrapper 等第三方文件沿用其原有许可和版权声明。

> **宿主集成提示**：`AGPL-3.0-only` 为强著佐权（copyleft）许可证。将 MiniUI 打包或链接进宿主应用并对外分发（或通过网络服务向用户提供基于修改版本的服务）时，需遵守 AGPL-3.0 的相应源码开放与许可条款；若宿主为闭源商业应用，请在接入前完成合规评估。
