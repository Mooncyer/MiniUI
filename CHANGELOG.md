# 变更记录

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
