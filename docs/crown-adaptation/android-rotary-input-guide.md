# Android 旋转输入／表冠适配指南

> 适用范围：Android 与 Wear OS 上通过旋钮、表冠或其他旋转控件产生滚动/调节输入的应用。不同设备的内核驱动、Android 输入分类、轴映射及事件分发可能不同；请先测量，再决定是否需要自定义处理。本文不绑定任何业务应用。
>
> 版本：1.0　实测日期：2026-12-31

## 快速结论

1. **不要只凭“表冠”名称假定输入源。** 先确认 Linux evdev 事件，再确认 Android `MotionEvent` 的 action、source 和轴值。
2. 常见路径是 `EV_REL/REL_WHEEL → ACTION_SCROLL + AXIS_VSCROLL`，但标准旋转编码器也可能使用 `SOURCE_ROTARY_ENCODER + AXIS_SCROLL`。两种映射不能混为一谈。
3. 优先让标准可滚动控件按平台默认方式处理；只有实测不满足需求、或应用必须统一接管事件时，再实现自定义分发。
4. 轴值、正负方向、每次增量和速度都不是通用常量。不要把某一设备的一次日志当作固定规格，也不要照抄未经校准的像素倍率。
5. `ACTION_SCROLL` 对指针类输入会派发到指针下方的 View。若界面布局改变了指针下的目标，事件看起来就会像“消失”；验证界面本身也必须保持稳定。

## 1. 输入链路与关键概念

Android 输入通常经过：硬件/固件 → Linux 输入驱动与 evdev → Android `EventHub`/`InputReader` → `InputDispatcher` → 窗口与 View。Linux 事件代码会根据设备描述和系统映射转换为 Android source、action 与 axis，因此应分别检查底层和应用层，而不是仅从其中一层推断另一层。[Android 输入架构](https://source.android.com/docs/core/interaction/input)

| 层 | 需要观察的内容 | 注意事项 |
|---|---|---|
| Linux evdev | `EV_REL`、`REL_WHEEL` 等 | `REL_WHEEL` 是相对滚轮输入，不等于“标准旋转编码器”声明。 |
| Android source | `event.source`、`InputDevice.getSources()` | `SOURCE_MOUSE` 为 `0x00002002`；`SOURCE_ROTARY_ENCODER` 为 `0x00400000`。source 是能力/解释提示，不是 action。 |
| Android action | 通常检查 `ACTION_SCROLL` | action 与 source 是两个独立字段；普通滚轮和旋转输入都可能产生 `ACTION_SCROLL`。 |
| Android axis | `AXIS_VSCROLL`、`AXIS_HSCROLL`、`AXIS_SCROLL` | 三个轴语义不同，不能把它们当作同一轴的随意回退顺序。 |

`MotionEvent.ACTION_SCROLL` 的值为 8，表示相对滚动量；常见垂直和水平滚轮分别放在 `AXIS_VSCROLL` 与 `AXIS_HSCROLL`。`AXIS_SCROLL` 是通用滚动轴，适用于既非严格垂直也非严格水平的设备，Android 文档以旋转编码器作为例子。[MotionEvent 参考](https://developer.android.com/reference/android/view/MotionEvent)

`SOURCE_MOUSE` 与 `SOURCE_ROTARY_ENCODER` 并非互换常量。某设备即使物理上是表冠，也可能由 Android 作为鼠标类/指针类输入上报；因此不要把 `SOURCE_ROTARY_ENCODER` 作为唯一入口条件。[InputDevice 参考](https://developer.android.com/reference/android/view/InputDevice)

## 2. 先采集设备事实

### 2.1 识别设备节点和能力

```sh
adb devices -l
adb shell getevent -lp
adb shell dumpsys input
```

在 `getevent -lp` 中根据设备名称和能力寻找可能的旋转设备；**不要依赖某次启动枚举得到的节点编号**。设备序号可因启动顺序、固件或外设变化而改变。`dumpsys input` 可进一步查看 Android 对应设备的 `Sources` 与 `Motion Ranges`。

### 2.2 抓取原始事件

可先监听所有输入节点，并从输出中按设备名称与能力定位事件来源：

```sh
adb shell getevent -lt
```

开始抓取后，实际缓慢旋转，再反向旋转，最后用 `Ctrl+C` 结束。记录：

- 是否有 `EV_REL` 及其代码（例如 `REL_WHEEL`）；
- 正反方向的原始符号；
- 一次慢速/快速旋转产生多少条事件、数值范围和事件频率；
- 是否伴随其他事件。

`getevent -lt` 常以十六进制展示值；若按有符号 32 位解读，`0xffffffff` 是 `-1`，`0x00000001` 是 `+1`。实际设备也可能一次报告多个计数，不能将示例数值视作每格固定增量。

### 2.3 在应用层记录 `MotionEvent`

调试构建中至少记录：`actionMasked`、`source`、`device.id/name`、`AXIS_VSCROLL`、`AXIS_SCROLL`、`AXIS_HSCROLL`，必要时还记录 `x/y`、时间戳和当前滚动位置。不要在正式版本逐条打印高频事件；可用计数器、采样日志或调试开关。

```kotlin
Log.d("InputProbe",
    "action=${event.actionMasked} source=0x${event.source.toString(16)} " +
    "device=${event.device?.name} " +
    "v=${event.getAxisValue(MotionEvent.AXIS_VSCROLL)} " +
    "scroll=${event.getAxisValue(MotionEvent.AXIS_SCROLL)} " +
    "h=${event.getAxisValue(MotionEvent.AXIS_HSCROLL)} " +
    "x=${event.x} y=${event.y}")
```

## 3. 处理策略

### 3.1 优先验证平台默认处理

先让目标滚动容器获得合适的焦点/命中条件，再用真实表冠验证。平台控件通常已实现滚轮或旋转输入的默认行为；若默认行为符合需求，不必在 Activity 顶层重复消费。

指针类 `ACTION_SCROLL` 会派发到指针当前所在的窗口/View，而不一定是触摸焦点所在的 View；其他类别事件的派发规则可能不同。[MotionEvent.ACTION_SCROLL 说明](https://developer.android.com/reference/android/view/MotionEvent#ACTION_SCROLL) 因而，检查事件时应同时看 `x/y` 与界面布局，尤其是自定义顶部工具条、弹窗、悬浮层、动画或动态高度内容。

Wear OS 文档描述的标准旋转输入行为不能自动证明某个 Android 分支、OEM 固件或自定义设备采用同一 source/axis；实际设备仍应按本指南采集。

### 3.2 只有在确有需要时集中接管

若需要在应用根层统一处理，建议遵循以下规则：

1. 只处理 `ACTION_SCROLL`，其他 generic motion 继续交给 `super`。
2. 先读取 `AXIS_VSCROLL`；只有设备语义明确表示通用旋转轴时才读取 `AXIS_SCROLL`。垂直页面不要把 `AXIS_HSCROLL` 当作垂直轴回退值。
3. 按当前页面状态选择实际可滚动的目标；优先当前可见/交互中的容器，并尊重嵌套滚动、焦点、选择控件、可访问性与页面切换逻辑。
4. 方向、轴语义和目标都已确认后才消费事件。若没有合适目标，或当前目标不能沿该方向滚动，应允许事件继续沿正常分发路径处理，而不是无条件吞掉。
5. 如果需要自定义换算，使用浮点余量避免小增量被逐次取整丢失；余量应按目标 View 管理，并在目标切换或页面销毁时重置。
6. 只有自定义滚动层确实消费了事件，才返回 `true`。集中接管会绕过子 View 原有处理，需明确由该层承担嵌套与边界行为。

示意代码（`findActiveScrollableView()` 和倍率应由具体 UI/设备策略提供；这不是可不经校准复制的完整控件）：

```kotlin
private var fractionalPixels = 0f
private var previousTarget: View? = null
private val pixelsPerAxisUnit = 1f // 仅示意：需按目标设备实测调整

override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
    if (event.actionMasked != MotionEvent.ACTION_SCROLL) {
        return super.dispatchGenericMotionEvent(event)
    }

    val vertical = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
    val rotary = event.getAxisValue(MotionEvent.AXIS_SCROLL)
    val delta = when {
        vertical != 0f -> vertical
        event.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER) && rotary != 0f -> rotary
        else -> return super.dispatchGenericMotionEvent(event)
    }

    val target = findActiveScrollableView()
        ?: return super.dispatchGenericMotionEvent(event)
    if (target !== previousTarget) {
        fractionalPixels = 0f
        previousTarget = target
    }

    // 负的垂直滚动量通常使内容向下移动；必须在实机确认方向。
    fractionalPixels += -delta * pixelsPerAxisUnit
    val pixels = fractionalPixels.roundToInt()
    val direction = when {
        pixels > 0 -> 1
        pixels < 0 -> -1
        fractionalPixels > 0f -> 1
        else -> -1
    }
    if (!target.canScrollVertically(direction)) {
        fractionalPixels = 0f
        return super.dispatchGenericMotionEvent(event)
    }
    if (pixels == 0) return true // 保留小增量，避免逐次取整丢失
    fractionalPixels -= pixels
    target.scrollBy(0, pixels)
    return true
}
```

Android API 26+ 提供 `ViewConfiguration.getScaledVerticalScrollFactor()` 作为像素换算参考；旧 API 需做版本兼容，且具体控件与 OEM 输入路径仍可能采用不同的处理方式。将它作为起点或保留平台默认滚动，再以真实输入测量手感；不要把 `48f`、`4f` 或某个固定“每格”数值当作通用规格。[ViewConfiguration 参考](https://developer.android.com/reference/android/view/ViewConfiguration#getScaledVerticalScrollFactor())

### 3.3 方向语义、倍率与边界

- **顺时针 / 逆时针定义**：表盘朝上、表冠位于右侧，从右侧注视表冠时所见的顺时针 / 逆时针滚动；等价于**面朝表盘时从下往上滚动为顺时针、从上往下滚动为逆时针**。
- **统一语义约定**：当表冠用于控制非典型可滚动页面、数值、缩放、翻页或事件时：
  - **顺时针**：统一对应**“增加”语义**（放大、前进、增加、变大、数值加、进度上升、下一项等）。
  - **逆时针**：统一对应**“减少”语义**（缩小、后退、减少、变小、数值减、进度下降、上一项等）。
- **可缩放页面推荐交互与锚点**：
  - 表冠滚动缩放（推荐可选支持）：锚点为**屏幕中心**；顺时针放大、逆时针缩小。
  - 双击滑动缩放（一般应支持）：锚点为**双击的第二次按压触点**。
  - 双指捏合 / 扩张缩放（一般应支持）：锚点为**两个触点的连线中点**。
  - 双击复位（一般应支持）：缩放后纯双击平滑复位至未缩放状态。
- 分别慢速测试正反方向，并用页面内容的实际运动确认轴值符号；不要仅凭轴名称推定正负值。
- 快速旋转可能改变事件频率、系统加速或合并后的轴增量；不要假设一格对应一条事件。
- 在列表顶部、中段、底部测试边界行为。边界时是否消费事件，取决于是否有父容器/相邻控件应接收输入。
- 对缩放、数值调整、分页或其他非滚动动作，定义独立语义与灵敏度；不要直接复用列表滚动倍率。

## 4. 可选共享库与异常处理

Manifest 的 `<uses-library android:required="false" />` 只能表达某个系统共享库是可选的、避免因该库缺失而阻止安装；它不会让缺失的运行时类自动存在，也不能保证依赖该类的调用安全。只有依赖的官方文档或实际安装/运行错误明确要求时才添加声明；若库/类可能不存在，仍需按 API 可用性做防护，并用完整堆栈定位异常来源。

不要把“加入可选库声明”当作通用的表冠修复方案。输入映射、事件分发与某个可选库异常是不同问题，应分别验证。

## 5. 通用验证流程

本章只描述验证条件，不绑定任何具体应用：

1. **准备稳定界面。** 使用待测页面或极简探针；确保滚动内容足够长，屏幕中心的指针/命中区域落在滚动目标内。日志面板、计数文本和按钮保持固定尺寸，不要因每条事件导致目标控件移位。
2. **采集设备能力。** 保存 `adb shell getevent -lp` 与 `adb shell dumpsys input` 中目标设备的名称、source 和 motion ranges。
3. **采集实体输入。** 在前台连续捕获目标 evdev 节点；慢速正向、反向各测一次，再做连续/快速旋转。记录事件时间和值，不仅记录“转了几次”。
4. **采集应用回调。** 同时记录 `ACTION_SCROLL` 数量、source、轴值、事件坐标、目标 View 的滚动位置；确认正反方向均可观察。
5. **比较默认与自定义策略。** 若有自定义接管，分别检查事件是否到达 Activity、目标容器是否消费、实际像素变化与目标内容是否相符。不要让两种处理路径同时滚动，避免重复消费。
6. **测边界和生命周期。** 在滚动范围两端、目标切换、页面返回/重建、屏幕休眠唤醒等情形重复测试；确认没有跳变、丢事件、重复滚动或异常。
7. **检查崩溃与 ANR。** 测试前后收集日志，并保存异常完整堆栈：

```sh
adb logcat -c
# 实体操作完成后
adb logcat -b crash -d -t 200
adb logcat -d -t 1000
```

Windows PowerShell 可用 `Select-String` 筛选输出；不要把 shell 管道语法假定为跨平台通用。

`adb shell input roll ...` 属于合成输入路径，不能证明实体表冠使用相同 evdev 设备、source、axis、分发命中或倍率。它最多用于辅助检查界面在某种滚动输入下的基本表现，最终验收应包含实体旋转。

## 6. 故障定位速查

| 观察 | 优先检查 |
|---|---|
| `getevent` 无输出 | 当前节点是否正确、设备是否被系统识别、旋转是否被系统/启动器截获。重新从 `getevent -lp` 找节点，不要沿用旧编号。 |
| 有原始事件，应用没有 `ACTION_SCROLL` | 查 `dumpsys input` 的 source/ranges、系统映射、前台窗口与设备策略；不能直接假定应用应收到旋转 source。 |
| 有 `ACTION_SCROLL`，轴值为 0 | 同时检查其他轴、source、设备 ID 和日志格式；确认读取的是正确事件与轴。 |
| 有正确轴值但 UI 不动 | 检查事件坐标命中目标、目标当前是否可滚、方向符号、布局是否移位、事件是否被其他层提前消费。 |
| 只有一个方向有效 | 检查轴正负号、边界判定与累积余量是否正确。 |
| 旋转后崩溃 | 保存完整堆栈，确认崩溃组件与触发 action；把输入事件问题和库/组件运行时兼容问题分开排查。 |
| 速度过快或过慢 | 从平台默认处理开始；如自定义换算，测轴单位到像素的实际比例并低幅度调整，不以 raw tick 数代替 Android 轴值。 |

## 7. OWW211 实测记录（设备样本，不是通用约定）

以下数据来自一台已连接的设备，仅用于说明“先测再决定”的方法：

- 设备报告：`OWW211`，Android 11 / API 30，build `OWW211_11_A.142`；屏幕 `378×496`，density `320`。
- Linux 输入设备 `pixart_pat9125` 报告 `EV_REL / REL_WHEEL`。节点编号属于运行时枚举结果，文档不保存固定值。
- `dumpsys input` 将该设备列为 source `0x00002002`（`SOURCE_MOUSE` 类），并报告 `VSCROLL` motion range `-1.0..1.0`；不是 `SOURCE_ROTARY_ENCODER`。
- 实体旋转到 Java 探针后观察到 `ACTION_SCROLL`、`source=0x2002`、`device=pixart_pat9125`，垂直轴 `VSCROLL` 有值；测试片段中 `SCROLL` 与 `HSCROLL` 为 0。raw 增量随旋转而变，未形成“每格固定一个值”的依据。
- 早期探针的状态区随事件文本变高，改变了屏幕中心指针下方的 View；所以早期原生模式“不动/中断”的表现不能作为设备不兼容证据。修正为固定布局后，120 秒同步采集到 156 条 raw `REL_WHEEL`（有符号值 `-2..+2`）；应用收到 156 个 `ACTION_SCROLL`，全部进入 `ScrollView.onGenericMotionEvent`，并记录到 134 次滚动位置变化，崩溃缓冲区无异常。这证明在本次固定布局和输入条件下，标准 `ScrollView` 原生处理有效。
- 120 秒窗口里正反方向都产生 `VSCROLL` 事件，`SCROLL`/`HSCROLL` 为 0；反向操作后最终截图回到 `Y=0`（列表顶部），而非没有发生滚动。探针画面上的 `N` 是 Activity 启动以来累计值（包含前一轮测试），不要将其与本轮清空后采集的 logcat 计数混淆。
- 一轮手动消费测试也确认 `ACTION_SCROLL` 可在 Activity 层观察并用于 `scrollBy`；当时使用的高倍率只是探针实验值，不是推荐配置。自定义倍率仍须按应用目标、显示密度和事件轴实测校准。

## 8. 参考资料

- [Android 输入架构（AOSP）](https://source.android.com/docs/core/interaction/input)
- [MotionEvent API](https://developer.android.com/reference/android/view/MotionEvent)
- [InputDevice API](https://developer.android.com/reference/android/view/InputDevice)
- [ViewConfiguration API](https://developer.android.com/reference/android/view/ViewConfiguration)
- [Wear OS 旋转输入指南](https://developer.android.com/training/wearables/user-input/rotary-input)
