# MiniUI

MiniUI is a native Android View component library written in Kotlin for smartwatches, focused on small-screen galleries, notes, and settings. It ships with an OLED black + ice-blue dark theme, a complete light theme, zero-stroke dialogs, reusable page templates, and lightweight motion primitives. It supports Android 6.0 (API 23+) and does not require Compose, Material, or RecyclerView.

[中文 README](README.md) · [Contributing](CONTRIBUTING.md) · [Changelog](CHANGELOG.md)

| Dark Gallery | Dark Notes | Light Settings |
| --- | --- | --- |
| ![OWW211 dark gallery](docs/assets/gallery-dark.png) | ![OWW211 dark notes](docs/assets/directory-dark.png) | ![OWW211 light settings](docs/assets/settings-light.png) |

## Highlights

- **Semantic Tokens (`schemaVersion: 2`)**: Pure Kotlin tokens for dark/light colors, spacing, corner radii, typography, round-screen safe margins, layout breakpoints, and (since `0.1.3`) motion specs (`MiniMotion` / `MiniEasing`), exported to `miniui-tokens.json` for cross-renderer use.
- **Zero-Stroke Dialogs & Templates**: `0.1.2` replaced bordered dialogs with flat `surface` cards (`CARD`) + compositor dim (`0.72f` dark / `0.50f` light) and a `FULLSCREEN` confirmation style; `0.1.3` extracts `ui.dialog()`, `ui.textField()`, `ui.column()`, `ui.scroll()`, `ui.scrollPage()`, `ui.actionPage()`, `ui.sectionHeader()`, and slotted `ui.itemRow()` to unify safe insets, IME resize behavior, and reduce host boilerplate.
- **Lightweight Motion System**: `0.1.3` adds stateless `MiniTransitions` primitives (API 23–25 animator-scale check, cached `PathInterpolator` presets, pure-`translationX` horizontal push/pop, content crossfade, opt-in press scale, and `cancelAndReset()`), `MiniDragFrame` touch coalescing, and compositor-driven dialog window animations that keep `dialog.dismiss()` synchronous; `0.2.0` fixes exit easing semantics (`standardEasing` / `mini_ease_standard.xml`) for `popHorizontal()`, `swapContent()` fade-out, and fullscreen dialog exit, and hardens interrupted-transition Z-order and stale-view cleanup.
- **UI/UX & Performance Baseline**: `header()` defaults to 2-line ellipsis truncation and supports optional `onTitleClick` ripple feedback; `MiniUiPalette` caches immutable `ColorStateList`s and bold `Typeface`s alongside zero-draw `GapDrawable` dividers, `MiniGradientDrawable` origin fast-path, and hoisted insets constants; `MiniTokens.Light` renders safely inside dark platform host themes.
- **Optional Crown Input**: `0.2.1` rebuilds `CrownDispatcher` around native-first defaults (removes `CrownMode.OPPO` and `AXIS_HSCROLL` fallback, adds `VERTICAL_WHEEL` / `ROTARY_ENCODER`, `fromPlatform()`, boundary pass-through, and `CrownDiagnostics`). See [`docs/crown-adaptation/`](docs/crown-adaptation/README.md).
- **Watch Full-Stack Utilities & Predictive Back to Home**: `0.2.1` adds `MiniSwipeBackLayout` (edge/fullscreen swipe-back + live translucent drag preview to launcher), `MiniBackDispatcher` (API 33 `OnBackInvokedCallback` / API 34+ `OnBackAnimationCallback`), `MiniHomeExit`, `MiniWindowBars`, `MiniDialogHost`, `MiniScrollState`, `MiniThemeHelper`, `MiniHaptics`, and opt-in `ui.motionSwitchRow()`, alongside the bundled [`docs/watch-app-development-guide.md`](docs/watch-app-development-guide.md).

## Integration

Download the Maven archive from [GitHub Releases](https://github.com/Mooncyer/MiniUI/releases/latest), register the extracted `maven/` directory in your `settings.gradle`, and add:

```groovy
dependencies { implementation 'mini.ui:miniui-view:0.2.1' }
```

Always depend on the Maven coordinate rather than copying a standalone AAR so that `miniui-tokens` is resolved automatically. Detailed design guidance, motion/template APIs, `RecyclerView` reuse patterns, and OPPO Watch crown integration are documented in [`docs/design-and-integration.md`](docs/design-and-integration.md) (Chinese).

## Repository Layout

| Path | Purpose |
| --- | --- |
| [`miniui-tokens/`](miniui-tokens/) | Pure Kotlin design tokens (colors, layout, motion) and JSON export (`schemaVersion: 2`) |
| [`miniui-view/`](miniui-view/) | Native Android controls, page/dialog templates, safe-area container, motion primitives (`MiniDragFrame`), window animations, and optional crown dispatcher |
| [`sample/`](sample/) | Standalone watch demo (gallery, notes, settings, transitions, and dialog/input preview) with bilingual resources |
| [`consumer-check/`](consumer-check/) | Independent dark platform-theme (including rendering `MiniTokens.Light`) and Material3 + RecyclerView consumer builds (Debug & R8 Release) |
| [`docs/`](docs/) | Design guide, benchmark data, screenshots, and [release notes](docs/releases/v0.2.0.md) |
| [`tools/`](tools/) | Device benchmark script, reproducible Maven packager, and Python unit tests |

## Build From Source

Requires JDK 17+, Android SDK Platform 36 (Build Tools 36.0.0+), and Python 3 (for packaging, benchmarking, and tool tests). Uses AGP 9.5.3 (built-in Kotlin), Kotlin 2.5.0, and Gradle 9.9.4 Wrapper (SHA-256 verified), compiling JVM 1.8 bytecode with `minSdk 23`. Downstream hosts (`MiniRead`, `MiniPic`) must upgrade to AGP 9.x / Kotlin 2.5.0 when adopting `0.1.2+`; `miniui-tokens.json` uses `schemaVersion: 2` starting in `0.1.3`. The single version source is `miniui.version` in [`gradle.properties`](gradle.properties).

```bash
python3 -m unittest discover -s tools/tests -v
./gradlew :miniui-tokens:test :miniui-view:testDebugUnitTest :miniui-view:lintDebug :sample:lintDebug :sample:assembleRelease :miniui-view:assembleDebugAndroidTest :sample:assembleDebugAndroidTest
./gradlew :miniui-tokens:exportTokens :miniui-tokens:publishReleasePublicationToMiniUiRepository :miniui-view:publishReleasePublicationToMiniUiRepository
./gradlew -p consumer-check :platform:assembleDebug :platform:assembleRelease :platform:lintDebug :material:assembleDebug :material:assembleRelease :material:lintDebug
python3 tools/package-maven.py --apk sample/build/outputs/apk/release/sample-release.apk
```

Without `MINIUI_SIGNING_*` environment variables, local demo release APKs are signed with the debug keystore for evaluation only. CI enforces PKCS#12 signing (`-PrequireReleaseSigning=true`) on `*-Beta` / `release/**` pushes and `workflow_dispatch` runs, and `publish-release.yml` publishes verified assets to GitHub Releases.

## License

Licensed under [GNU Affero General Public License v3.0](LICENSE) (`AGPL-3.0-only`). Strong copyleft obligations apply when linking or distributing MiniUI within host applications; review compliance requirements before using it in closed-source or commercial apps.
