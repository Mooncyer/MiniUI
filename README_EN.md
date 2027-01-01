# MiniUI

[![CI](https://github.com/Mooncyer/MiniUI/actions/workflows/ci.yml/badge.svg)](https://github.com/Mooncyer/MiniUI/actions/workflows/ci.yml)
[![License: AGPL-3.0-only](https://img.shields.io/badge/License-AGPL--3.0--only-blue.svg)](LICENSE)
[![Latest release](https://img.shields.io/github/v/release/Mooncyer/MiniUI?display_name=tag)](https://github.com/Mooncyer/MiniUI/releases)

MiniUI is a native Kotlin Android View component library and full-stack foundation for smartwatches, focused on small-screen galleries, notes, utilities, and settings. It ships with an OLED black + ice-blue dark theme, a complete light theme, zero-stroke dialogs, page templates, lightweight motion primitives, predictive back to home, and optional crown dispatch. Compatible with Android 6.0 (API 23+) with no Compose, Material, or RecyclerView requirement.

[中文 README](README.md) · [Core Design Principles](essential_design.md) · [Design & Integration Guide](docs/design-and-integration.md) · [Watch App Dev Guide](docs/watch-app-development-guide.md) · [Changelog](CHANGELOG.md)

| Dark Gallery | Dark Notes | Light Settings |
| --- | --- | --- |
| ![OWW211 dark gallery](docs/assets/gallery-dark.png) | ![OWW211 dark notes](docs/assets/directory-dark.png) | ![OWW211 light settings](docs/assets/settings-light.png) |

## Highlights

- **Semantic Tokens (`schemaVersion: 2`)**: Pure Kotlin colors, spacing, corner radii, typography, round-screen safe margins, layout breakpoints, and motion specs (`MiniMotion` / `MiniEasing`), exportable to `miniui-tokens.json`.
- **Zero-Stroke Dialogs & Templates**: Flat `CARD` and `FULLSCREEN` dialogs with `ui.dialog()`, `ui.textField()`, `ui.column()`, `ui.scroll()`, `ui.scrollPage()`, `ui.actionPage()`, `ui.sectionHeader()`, and slotted `ui.itemRow()`. `0.2.2-Beta` adds `MiniDialogSwipe.attach()` for unified swipe-to-dismiss dialogs.
- **Lightweight Motion & Rendering**: Compositor-only `MiniTransitions` respecting system animator settings, VSync-coalesced `MiniDragFrame`, cached `MiniUiPalette` resources, zero-draw `GapDrawable`, and `MiniGradientDrawable` fast path.
- **Full-Stack Host Utilities & Predictive Back to Home**: `MiniSwipeBackLayout`, `MiniBackDispatcher` (API 33 `OnBackInvokedCallback` / API 34+ `OnBackAnimationCallback`), `MiniHomeExit` (`0.2.2-Beta` adds `removeTask = true` overload), `MiniWindowBars`, `MiniDialogHost`, `MiniScrollState`, `MiniThemeHelper`, `MiniHaptics`, and `ui.motionSwitchRow()`, plus `values-v29/styles.xml` with `forceDarkAllowed="false"`.
- **Optional Crown Input**: `CrownDispatcher` supports `STANDARD`, `VERTICAL_WHEEL`, and `ROTARY_ENCODER` (removes `CrownMode.OPPO` and unconditional `AXIS_HSCROLL` fallback) without swallowing boundary events. See [`docs/crown-adaptation/`](docs/crown-adaptation/README.md).
- **Updated Sample App (`0.2.2-Beta`)**: `sample` moves to `applicationId` `mini.ui` (`versionCode=6`) with new XML adaptive icons, progressive-disclosure settings, zero-network `ACTION_VIEW` update check, `onStop()`/`onTrimMemory()` cleanup, and `finishAndRemoveTask()` home exit.

## Download & Integration

Download `miniui-0.2.3-Beta-maven.zip` or `MiniUI-v0.2.3-Beta.apk` with `SHA256SUMS.txt` from [GitHub Releases](https://github.com/Mooncyer/MiniUI/releases/latest), register the extracted `maven/` directory, and add:

```groovy
dependencies { implementation 'mini.ui:miniui-view:0.2.3-Beta' }
```

Always depend on the Maven coordinate rather than copying a standalone AAR so that `miniui-tokens` resolves transitively.

> **Release naming policy**: ABI splits are omitted unless strictly needed; APKs follow `MiniPic-v0.2.0.apk` (or `MiniPic-v0.2.0-armeabi-v7a.apk` when split).
> **Upgrade note**: The sample app `applicationId` changed from `mini.ui.sample` to `mini.ui`. Uninstall the previous sample package if you do not want both installed side by side.

## Permissions & Privacy

- `miniui-tokens` and `miniui-view` have zero third-party runtime dependencies and inject no permissions.
- The `sample` app requests zero network or storage permissions and contains no ads or telemetry. "Check for updates" opens the Releases URL in the system browser.

## Stack & Requirements

| Item | Value |
| --- | --- |
| Sample Application ID | `mini.ui` (`namespace` & packages remain `mini.ui.sample`) |
| Version | `0.2.3-Beta` (`sample` `versionCode=6`) |
| Min / Target / Compile SDK | API 23 / API 35 / API 36 |
| Toolchain | Kotlin `2.5.0`, AGP `9.5.3`, Gradle `9.9.4`, JDK 17+ |
| Packaging scripts | Python 3 |

## Build From Source

```bash
python3 -m unittest discover -s tools/tests -v
./gradlew :miniui-tokens:test :miniui-view:testDebugUnitTest :miniui-view:lintDebug :sample:lintDebug :sample:assembleRelease :miniui-view:assembleDebugAndroidTest :sample:assembleDebugAndroidTest
./gradlew :miniui-tokens:exportTokens :miniui-tokens:publishReleasePublicationToMiniUiRepository :miniui-view:publishReleasePublicationToMiniUiRepository
./gradlew -p consumer-check :platform:assembleDebug :platform:assembleRelease :platform:lintDebug :material:assembleDebug :material:assembleRelease :material:lintDebug
python3 tools/package-maven.py --apk sample/build/outputs/apk/release/sample-release.apk
```

Use `gradlew.bat` / `python` on Windows PowerShell. CI enforces PKCS#12 signing (`-PrequireReleaseSigning=true`) for beta and release builds.

## Repository Layout

| Path | Purpose |
| --- | --- |
| [`miniui-tokens/`](miniui-tokens/) | Pure Kotlin design tokens and JSON export (`schemaVersion: 2`) |
| [`miniui-view/`](miniui-view/) | Native View controls, page/dialog templates, swipe-back/host utilities, motion, and crown dispatch |
| [`sample/`](sample/) | Standalone watch demo (`mini.ui`) with bilingual strings and XML adaptive icons |
| [`consumer-check/`](consumer-check/) | Platform-theme and Material3 + RecyclerView consumer verification (Debug & R8 Release) |
| [`docs/`](docs/) | Design guide, watch dev guide, crown adaptation profiles, benchmarks, and release notes |
| [`tools/`](tools/) | Deterministic Maven packager, device benchmark script, and Python unit tests |

## License

Licensed under [GNU Affero General Public License v3.0](LICENSE) (`AGPL-3.0-only`). Strong copyleft obligations apply when linking or distributing MiniUI within host applications.
