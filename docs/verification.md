# 验收与复测

## 测试矩阵

| 目标 | 应验证的内容 |
| --- | --- |
| JVM | 对比度、渐变各色标和按压、布局断点、JSON 模式、表冠轴优先级与小数累积 |
| Maven 消费者 | 独立平台主题、`targetSdk 30`、JVM 8，及 Material3 + RecyclerView 主题、`targetSdk 35`、JVM 17；均只使用发布坐标构建 Debug 与 R8 Release |
| Android API 23 | 原生组件可创建、绑定和交互；旧版 API 防护 |
| Android API 30 和 35 | 主题、手表窄屏、配置变更、控件语义、确认/取消与截图；35 重点检查边到边 |
| OWW211 | 实际屏幕参数、实体表冠慢/快/反向和跨页重绑、无新增崩溃，以及帧时间和内存预算 |

通过 Android instrumentation 或等价人工验证检查 200dp 圆角矩形和圆屏、深/浅主题、中英文、字体 1.0/1.3/2.0。检查标题、原生开关/单选/滑块和长文件名的无障碍语义；检查操作入口都能滚动到达。仿真只验证对应软件路径，不能替代实体表冠或设备性能结论。

```bash
python3 -m unittest discover -s tools/tests -v
./gradlew :miniui-view:assembleDebugAndroidTest :sample:assembleDebugAndroidTest
./gradlew :miniui-view:connectedDebugAndroidTest :sample:connectedDebugAndroidTest
```

## OWW211 性能

在同一设备、刷新率、电量状态和屏幕配置下用样例的 release APK；提前记录 `adb shell wm size`、`adb shell wm density`、系统版本和刷新率。样例的 `baseline` 模式尽量复现相同图片/行高/项目数、布局和滚动容器，只有重复的封面和文档行改为简单原生 View，避免比较两个完全不同的应用。切勿改用 debug 包或把模拟器数据当作真机预算。

1. 在相册、笔记目录分别执行纯原生和 MiniUI 路径。进入相同内容并预热，重置 `gfxinfo`，做同样的纵向滑动序列；在设备状态稳定后采样 PSS。每组 5 次，交替顺序，保留原始输出。不使用 `adb shell input roll` 代替实体表冠。
2. 对 `gfxinfo framestats` 排除 `Flags != 0` 及无效时间，记录 `FrameCompleted - IntendedVsync` 的 P95 和超出帧截止时间的比例。使用设备报告的 `FrameDeadline`，没有该字段时按测得刷新率的周期作为截止时间。不要把应用未绘制时的空闲时间算作帧。
3. 预算：MiniUI P95 帧时比基线增加 ≤10%、卡顿率增加 ≤2 个百分点、PSS 增加 ≤2 MiB。压缩 APK 体积预算为 ≤200 KiB，必须有同等配置但完全移除库依赖的独立 APK 才能验证，运行时 `baseline` 分支不能证明该指标。AAR/JAR 及 APK 绝对大小独立记录。
4. 实体旋钮：确认两个方向、缓慢累积、连续快速转动、页边缘、切换页面后仍可靠；用 `adb logcat -b crash -t 200` 检查是否发生 RSB 路径异常。只有实际转动旋钮才视为成功。

```bash
adb -s YOUR_SERIAL install -r sample/build/outputs/apk/release/sample-release.apk
python3 tools/benchmark-watch.py --serial YOUR_SERIAL --hz 60 --swipes 8 --check-budgets
```

替换为实际设备和刷新率。可用 `--light` 测量浅色主题，`--swipes` 增加每轮有效帧数以降低单帧波动，`--check-budgets` 在超预算时返回非零退出码。脚本默认将原始 `framestats`、`meminfo` 和汇总 JSON 写入 `build/benchmark/`。

构建结果及实际完成的设备验收见[验收记录](verification-results.md)。未测项目不推断运行质量。
