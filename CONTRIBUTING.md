# 贡献指南

感谢关注 MiniUI。提交改动前请先阅读以下约定。

## 开发环境

- JDK 17
- Android SDK Platform 35（项目当前保持 AGP 8.1.0 和 Kotlin 1.9.20 以匹配现有宿主）
- Python 3（仅打包脚本、性能脚本与工具单测使用）

## 本地验证

```bash
python3 -m unittest discover -s tools/tests -v
./gradlew :miniui-tokens:test :miniui-view:testDebugUnitTest :miniui-view:lintDebug :sample:lintDebug :sample:assembleRelease :miniui-view:assembleDebugAndroidTest :sample:assembleDebugAndroidTest
./gradlew :miniui-tokens:exportTokens :miniui-tokens:publishReleasePublicationToMiniUiRepository :miniui-view:publishReleasePublicationToMiniUiRepository
./gradlew -p consumer-check :platform:assembleDebug :platform:assembleRelease :material:assembleDebug :material:assembleRelease
python3 tools/package-maven.py --apk sample/build/outputs/apk/release/sample-release.apk
```

涉及 UI、安全区或表冠输入时，尽量在真机或对应 API 模拟器运行：

```bash
./gradlew :miniui-view:connectedDebugAndroidTest :sample:connectedDebugAndroidTest
```

## 发布产物与命名约定

- 如无必要，不再提供 ABI 分包；无 native `.so` 的纯 Kotlin/Java 应用仅发布单通用 APK。
- APK 文件命名应形如 `MiniPic-v0.2.0.apk`（无分包）或 `MiniPic-v0.2.0-armeabi-v7a.apk`（如有分包）；本仓库演示应用对应 `MiniUI-v<version>.apk`。

## 代码与文档约定

- 保持零额外运行时依赖（`miniui-view` 仅依赖 `miniui-tokens` 与 Android 平台 API 23+）。
- 不要在 `onMeasure()` 中直接修改子视图树或向上传播 `requestLayout()`。
- 程序化更新控件状态（如 `isChecked`、`selectedIndex`、`value`）不应触发面向用户的变更回调。
- 涉及新增或修改公开组件时，请同步更新测试、示例或 `consumer-check` 及中文文档。
- 提交贡献即表示你同意在项目采用的 `AGPL-3.0-only` 许可证下发布该贡献。
