# MiniUI

MiniUI 是为 Android 手表设计的 Kotlin 原生 View 组件库，适合在小屏上构建相册、笔记和设置。默认使用黑底与冰蓝强调色，提供浅色主题。兼容 Android 6.0（API 23）及以上，不要求接入 Compose、Material 或 RecyclerView。开发或 AI 辅助改动前，请先阅读[核心设计目标与初心](essential_design.md)。

| 深色相册 | 深色笔记 | 浅色设置 |
| --- | --- | --- |
| ![OWW211 深色相册](docs/assets/gallery-dark.png) | ![OWW211 深色笔记](docs/assets/directory-dark.png) | ![OWW211 浅色设置](docs/assets/settings-light.png) |

## 接入

从 [GitHub 发行版](https://github.com/Mooncyer/MiniUI/releases/latest) 获取 Maven 压缩包，将解压出的 `maven/` 目录加入宿主的依赖仓库，再添加：

```groovy
dependencies { implementation 'mini.ui:miniui-view:0.1.0' }
```

建议通过 Maven 坐标接入，不要只复制单个 AAR，以免遗漏 Token 依赖。仓库配置、常用组件和 OPPO Watch 表冠接入见[设计与接入指南](docs/design-and-integration.md)。使用或分发前请阅读[许可证](#许可证)。

## 目录

| 目录 | 用途 |
| --- | --- |
| [`miniui-tokens/`](miniui-tokens/) | 纯 Kotlin 设计变量及 JSON 导出，供其他渲染器复用 |
| [`miniui-view/`](miniui-view/) | Android 原生控件、安全区及可选表冠输入 |
| [`sample/`](sample/) | 独立手表演示，包含相册、笔记和设置 |
| [`consumer-check/`](consumer-check/) | 独立构建，验证平台主题和 Material3 宿主从 Maven 接入 |
| [`docs/`](docs/) | 设计指南、验收数据、真机截图及[版本记录](docs/releases/v0.1.0.md) |
| [`tools/`](tools/) | 真机性能复测和 Maven 打包脚本 |

## 从源码构建

需要 JDK 17、Android SDK Platform 35 和 Python 3（仅打包或测量使用）。项目自带 Gradle 8.13 Wrapper；Windows 命令行可用 `gradlew.bat` 替代 `./gradlew`。

```bash
./gradlew :miniui-tokens:test :miniui-view:testDebugUnitTest :miniui-view:lintDebug :sample:lintDebug :sample:assembleRelease
./gradlew :miniui-tokens:exportTokens :miniui-tokens:publishReleasePublicationToMiniUiRepository :miniui-view:publishReleasePublicationToMiniUiRepository
./gradlew -p consumer-check :platform:assembleDebug :material:assembleDebug
python tools/package-maven.py
```

Maven 交付包生成到 `build/miniui-0.1.0-maven.zip`，演示 APK 生成到 `sample/build/outputs/apk/release/sample-release.apk`。为匹配现有宿主，项目使用 AGP 8.1.0 和 Kotlin 1.9.20；构建会提示 AGP 的官方测试范围不含 `compileSdk 35`。演示 APK 使用调试密钥签名，仅供体验与测量，不用于商店发布。

[验收记录](docs/verification-results.md) · [复测方法](docs/verification.md)

## 许可证

MiniUI 采用 [GNU Affero 通用公共许可证第 3 版](LICENSE)，SPDX 标识为 `AGPL-3.0-only`。许可证文件保留官方英文原文；Gradle Wrapper 等第三方文件沿用其原有许可和版权声明。
