# MiniUI 0.1 验收记录

设备：OPPO Watch OWW211，Android 11（API 30），60 Hz，378 × 496 px，320 dpi，物理宽度约 189dp。性能采样时 USB 供电，电量 100%，起始电池温度 29.5°C。未修改 MiniPic 或 MiniRead 的源码和设备数据。

| 项目 | 结果 |
| --- | --- |
| JVM 测试 | 15 项通过：主题与对比度、梯度角度、布局断点、滑块范围、表冠轴与分数增量等 |
| Android Lint | 组件库与样例均通过，无错误；组件库仍有程序化 View 构造及 `Switch` 触控委托的提示，后者由原生 `Switch` 保留点击行为 |
| 独立宿主构建 | 两个宿主均通过 Maven 解析同一发布产物并完成打包：平台主题 / target 30 / JVM 8，Material3 + RecyclerView / target 35 / JVM 17。仅验证构建，不代表在 API 35 设备运行 |
| OWW211 自动化 | 组件库 5 项、样例 3 项均通过。含自动构造的表冠事件、主题重建后设置及滚动位置、按钮像素及状态、最小触区与视图回收绑定 |
| 200dp 布局 | 在 API 30 真机进程中用构造的 200dp 圆屏与 176dp 净宽矩形 View 测量，验证安全留白、1.0× / 2.0× 字体及触区；1.3× 双列断点经 JVM 测试。189dp 真机相册正确回退为单列 |
| OWW211 实体表冠 | 用户在 Release 样例的笔记、设置两页实际转动，确认慢转、连续快转、边缘反向和切页重绑均正常，未闪退；ADB 采集窗口未录到原始旋转事件，结果依据人工操作确认。之后检查 crash buffer，未见 MiniUI 或 WearVision RSB 崩溃 |
| 其他 Android 版本 | API 23、API 35 未做运行验收；未在独立圆屏硬件上测试 |

[深色相册](assets/gallery-dark.png) · [深色笔记](assets/directory-dark.png) · [浅色设置](assets/settings-light.png)

## Release 滚动性能

同一 Release APK、同页内容、同一滑动序列，各路径五次、交替顺序，表中为每项中位数。设备不提供 `FrameDeadline`，超帧率按 60 Hz 的 16.67 ms 计算，每轮有 48–50 个有效绘制帧。测量是与样例内简单原生控件的对照，不等于与 MiniPic 或 MiniRead 整个应用的性能比较。

| 页面 | P95 帧时：原生 → MiniUI（预算 ≤ +10%） | 超帧率：原生 → MiniUI（预算 ≤ +2 个百分点） | PSS：原生 → MiniUI（预算 ≤ +2 MiB） |
| --- | ---: | ---: | ---: |
| 相册 | 24.20 → 21.68 ms（−10.41%，通过） | 26.53% → 20.83%（−5.70 个百分点，通过） | 21,303 → 21,337 KiB（+34 KiB，通过） |
| 笔记目录 | 16.41 → 17.32 ms（+5.54%，通过） | 4.17% → 6.25%（+2.08 个百分点，**未达标**） | 21,178 → 21,214 KiB（+36 KiB，通过） |

目录超帧率比预算多 0.08 个百分点，每次测试的有效帧数有限，一帧约改变 2 个百分点。这个结果不能证明有稳定的回退，也不能按达标处理。后续可增加每次采样的有效帧，再对同一基线复测。

[逐轮数据与汇总 JSON](data/oww211-v0.1.0-benchmark.json) · [采集脚本](../tools/benchmark-watch.py)

## 产物体积

原始测量所用的演示 APK 约 75 KiB；同批 AAR 约 52 KiB，Token JAR 约 18 KiB。0.1.0 发行附件见 [GitHub 发行版](https://github.com/Mooncyer/MiniUI/releases/tag/v0.1.0)。这些是压缩产物的绝对大小，未构建不依赖 MiniUI 的独立配对 APK，因此没有引入库前后的 APK 体积差值。
