# MiniUI

MiniUI is a native Android View component library written in Kotlin for smartwatches, focused on small-screen galleries, notes, and settings. It ships with an OLED black + ice-blue dark theme and a full light theme, supports Android 6.0 (API 23+), and does not require Compose, Material, or RecyclerView.

[中文 README](README.md) · [Contributing](CONTRIBUTING.md) · [Changelog](CHANGELOG.md)

| Dark Gallery | Dark Notes | Light Settings |
| --- | --- | --- |
| ![OWW211 dark gallery](docs/assets/gallery-dark.png) | ![OWW211 dark notes](docs/assets/directory-dark.png) | ![OWW211 light settings](docs/assets/settings-light.png) |

## Integration

Download the Maven archive from [GitHub Releases](https://github.com/Mooncyer/MiniUI/releases/latest), register the extracted `maven/` directory in your `settings.gradle`, and add:

```groovy
dependencies { implementation 'mini.ui:miniui-view:0.1.2-Beta' }
```

Always depend on the Maven coordinate rather than copying a standalone AAR so that `miniui-tokens` is resolved automatically. Detailed design guidance, `RecyclerView` reuse patterns, and OPPO Watch crown integration are documented in [`docs/design-and-integration.md`](docs/design-and-integration.md) (Chinese).

## Repository Layout

| Path | Purpose |
| --- | --- |
| [`miniui-tokens/`](miniui-tokens/) | Pure Kotlin design tokens and JSON export for other renderers |
| [`miniui-view/`](miniui-view/) | Native Android controls, safe-area container, and optional crown dispatcher |
| [`sample/`](sample/) | Standalone watch demo (gallery, notes, settings) with bilingual resources |
| [`consumer-check/`](consumer-check/) | Independent platform-theme and Material3 + RecyclerView consumer builds (Debug & R8 Release) |
| [`docs/`](docs/) | Design guide, benchmark data, screenshots, and release notes |
| [`tools/`](tools/) | Device benchmark script, reproducible Maven packager, and Python unit tests |

## Build From Source

Requires JDK 17+, Android SDK Platform 36 (Build Tools 36.0.0+), and Python 3 (for packaging, benchmarking, and tool tests). Uses AGP 9.5.3 (built-in Kotlin), Kotlin 2.5.0, and Gradle 9.9.4 Wrapper (SHA-256 verified), compiling JVM 1.8 bytecode with `minSdk 23`. Downstream hosts (`MiniRead`, `MiniPic`) must upgrade to AGP 9.x / Kotlin 2.5.0 when adopting `0.1.2-Beta`. The single version source is `miniui.version` in [`gradle.properties`](gradle.properties).

```bash
python3 -m unittest discover -s tools/tests -v
./gradlew :miniui-tokens:test :miniui-view:testDebugUnitTest :miniui-view:lintDebug :sample:lintDebug :sample:assembleRelease
./gradlew :miniui-tokens:exportTokens :miniui-tokens:publishReleasePublicationToMiniUiRepository :miniui-view:publishReleasePublicationToMiniUiRepository
./gradlew -p consumer-check :platform:assembleDebug :platform:assembleRelease :material:assembleDebug :material:assembleRelease
python3 tools/package-maven.py --apk sample/build/outputs/apk/release/sample-release.apk
```

Without `MINIUI_SIGNING_*` environment variables, local demo release APKs are signed with the debug keystore for evaluation only. CI release builds pass `-PrequireReleaseSigning=true` to require PKCS#12 signing.

## License

Licensed under [GNU Affero General Public License v3.0](LICENSE) (`AGPL-3.0-only`). Strong copyleft obligations apply when linking or distributing MiniUI within host applications; review compliance requirements before using it in closed-source or commercial apps.
