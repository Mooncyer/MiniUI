# OPPO Watch 3 Pro（OWW211）表冠适配指南

> **适用设备**：OPPO Watch 3 Pro，设备型号/产品名 `OWW211`。
>
> **本文定位**：面向该型号及相同系统分支的 Android 应用适配参考，优先使用平台默认滚动行为；设备输入映射以本次连接设备的实测为准，不把它推广为所有 OPPO Watch 或所有固件版本的通用规格。
>
> **证据标记**：
> - **[实测]**：在当前 OWW211 设备、当前固件和实体表冠旋转上采集到的结果。
> - **[建议]**：适合应用实现的工程做法，但仍应在目标应用中验收。
> - **[未测]**：本次没有验证，不应依据本文直接作出结论。

## 1. 先给结论

1. **OWW211 的旋转表冠不是以 `SOURCE_ROTARY_ENCODER` 上报。** 本次设备把它识别为 `SOURCE_MOUSE` 类输入，Android source 为 `0x00002002`。
2. **本次实测的应用层路径是：**

   ```text
   pixart_pat9125 / EV_REL / REL_WHEEL
       → Android source 0x2002（SOURCE_MOUSE 类）
       → MotionEvent.ACTION_SCROLL
       → MotionEvent.AXIS_VSCROLL
       → ScrollView 默认滚动
   ```

3. 对纵向页面，先让 `ScrollView`、`ListView`、`RecyclerView` 或应用实际使用的滚动容器按平台默认方式工作；不要因为硬件叫“表冠”就先在 Activity 根层拦截。
4. 事件轴、正负方向、事件频率和增量受固件、系统映射、旋转速度及当前页面影响。不要把一次测试中的 `±1`、`±4`、`±10` 或某个像素倍率写成 OWW211 的硬件常量。
5. `ACTION_SCROLL` 对指针类输入会发送给指针下方的窗口/View。OWW211 验证时，状态文本动态变高曾经改变了指针命中区域，造成“前几次能滚、随后像丢事件”的假象；验证界面必须保持命中区域稳定。

## 2. 本次确认的设备资料

以下资料由 ADB 和实体旋转测试取得；它们描述的是当前连接的这台设备。

| 项目 | 本次设备值 | 证据与限制 |
|---|---|---|
| 产品/型号 | `OWW211` | `adb devices -l`、`ro.product.model`、`ro.product.device` |
| 用户确认的商品名 | OPPO Watch 3 Pro | 与设备型号对应；商品名不是 Android 输入 source |
| 制造商/品牌 | `OPPO` | `ro.product.manufacturer`、`ro.product.brand` |
| Android | 11 / API 30 | `ro.build.version.release`、`ro.build.version.sdk` |
| 构建号 | `OWW211_11_A.142` | `ro.build.display.id` |
| 屏幕 | 378 × 496 px | `wm size`；应用仍应读取运行时尺寸 |
| 密度 | 320 dpi | `wm density`；不要据此推导表冠每格像素 |
| 旋转输入设备 | `pixart_pat9125` | `getevent -lp`、`MotionEvent.device.name` |
| evdev 节点 | 运行时枚举 | 每次从当前能力列表识别；本指南不固定节点编号 |
| Linux 能力 | `EV_REL / REL_WHEEL` | `getevent -lp` |
| Android source | `0x00002002`，`SOURCE_MOUSE` 类 | `dumpsys input` 与应用日志 |
| Motion range | `VSCROLL -1.0..1.0` | `dumpsys input` 的设备范围，不代表每条应用事件的最终增量 |
| `SOURCE_ROTARY_ENCODER` | 本次未出现 | 不要将其作为 OWW211 的唯一入口 |

### 2.1 不要固化输入节点编号

输入节点编号不是设备型号的一部分。每次调试都应先执行：

```sh
adb shell getevent -lp
adb shell dumpsys input
```

可先监听所有输入节点，再根据设备名 `pixart_pat9125` 和能力 `REL_WHEEL` 识别当前来源：

```sh
adb shell getevent -lt
```

节点编号可能在重启、固件更新或外设枚举变化后改变。文档、脚本和应用代码不要依赖某次启动的节点编号。

## 3. OWW211 的输入层级

Android 输入通常经过：

```text
硬件/固件 → Linux evdev → EventHub/InputReader
→ InputDispatcher → Window/View → MotionEvent
```

在 OWW211 上，物理表冠名称与 Android source 并不是一一对应关系。当前证据表明它先作为 `REL_WHEEL`，再以鼠标类 source 进入应用；因此下面两类设备不能混用：

| 输入类型 | 典型 Android 读取方式 | OWW211 本次实测 |
|---|---|---|
| 鼠标/滚轮类垂直滚动 | `ACTION_SCROLL` + `AXIS_VSCROLL` | **是** |
| 标准旋转编码器 | `SOURCE_ROTARY_ENCODER` + `AXIS_SCROLL` | **未出现** |
| 水平滚轮 | `AXIS_HSCROLL` | 本次为 0 |

`ACTION_SCROLL` 的 action 值是 8。它与 source 是两个独立字段；不要写成“只要 action 是 8 就是旋转编码器”，也不要写成“只有 `SOURCE_ROTARY_ENCODER` 才是表冠”。[MotionEvent API](https://developer.android.com/reference/android/view/MotionEvent)

## 4. 推荐的适配顺序

### 4.1 第一步：让标准滚动控件先工作

[建议]

1. 使用应用本来需要的标准滚动容器。
2. 确保滚动内容确实超过视口高度。
3. 让表冠指针/命中位置落在滚动容器上，而不是顶部按钮、动态日志区或悬浮层上。
4. 先不在 Activity 根层消费事件，直接观察标准控件是否滚动。
5. 只有默认行为不符合业务需求时，才考虑自定义接管。

本次固定布局探针的 120 秒实体测试结果：

- raw 层：156 条 `REL_WHEEL`；有符号值范围为 `-2..+2`。
- Activity 层：156 条 `ACTION_SCROLL`。
- `ScrollView.onGenericMotionEvent`：156 条进入控件。
- 位置变化：134 次 `SCROLLED` 回调。
- 测试期间正、反方向均产生 `VSCROLL`；`AXIS_SCROLL` 和 `AXIS_HSCROLL` 为 0。
- 反向操作后最终截图回到 `Y=0`，即列表顶部；这不表示测试期间没有滚动。
- crash buffer：未发现异常。

该结果只说明：在当前 OWW211 固件、固定布局、前台探针和实体旋转条件下，平台 `ScrollView` 能正常处理旋转输入。它不是对所有页面、所有 ROM 或所有第三方滚动容器的保证。

### 4.2 第二步：确认事件命中目标

指针类 `ACTION_SCROLL` 会派发到指针当前所在的窗口/View，而不一定是触摸焦点所在的 View。应用应特别检查：

- `MotionEvent.x/y` 是否仍位于滚动目标范围内；
- 顶部标题、按钮、弹窗、悬浮层是否覆盖了命中区域；
- 事件计数文本是否因内容变长而推动滚动容器下移；
- 列表滚动过程中，命中目标是否被动画或重新布局替换；
- 屏幕休眠/唤醒后，指针位置和前台窗口是否改变。

验证面板的日志区域应固定行数或固定高度。不要每收到一条事件就增加一行可见文本。

## 5. 应用层诊断

调试构建中建议记录 action、source、设备名和三个轴；不要在正式版本逐条输出高频事件。

### 5.1 Kotlin 诊断片段

```kotlin
fun describeCrownEvent(event: MotionEvent): String {
    val device = event.device
    return buildString {
        append("action=").append(event.actionMasked)
        append(" source=0x").append(event.source.toString(16))
        append(" device=").append(device?.name ?: "<null>")
        append(" id=").append(device?.id ?: -1)
        append(" v=").append(event.getAxisValue(MotionEvent.AXIS_VSCROLL))
        append(" scroll=").append(event.getAxisValue(MotionEvent.AXIS_SCROLL))
        append(" h=").append(event.getAxisValue(MotionEvent.AXIS_HSCROLL))
        append(" x=").append(event.x)
        append(" y=").append(event.y)
    }
}

override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
    if (event.actionMasked == MotionEvent.ACTION_SCROLL) {
        Log.d("Oww211Input", describeCrownEvent(event))
    }
    return super.dispatchGenericMotionEvent(event)
}
```

OWW211 上重点应看到类似：

```text
action=8 source=0x2002 device=pixart_pat9125
v=<非零> scroll=0.0 h=0.0
```

`v` 的具体值不能写死。实测日志中既出现整数，也出现小数；120 秒窗口的 Android `VSCROLL` 值约为 `-8..+8`，正负方向都出现。这个范围只是本次操作片段的统计，不是 API 合同。

### 5.2 与 raw evdev 同步采集

为了区分“硬件没有事件”和“应用没有收到事件”，应同时开两个窗口：

```powershell
adb shell getevent -lt > raw-oww211.txt
```

另一个窗口清空并采集应用日志：

```powershell
adb logcat -c
# 让设备保持目标应用在前台，实体表冠正向、反向各旋转一段时间
adb logcat -s Oww211Input:D CrownProbe:I
```

若要缩小输出范围，可传入本次运行时识别出的节点；不要将该节点编号写进可复用文档、生产代码或脚本。日志时间必须覆盖用户操作窗口；过早读取 logcat 可能得到“零事件”的假阴性。

## 6. 什么时候需要自定义消费

仅在以下情况之一成立时考虑自定义处理：

- 目标控件确实没有处理 OWW211 的 `AXIS_VSCROLL`；
- 页面需要把旋转映射为非滚动动作，例如数值调整、缩放或分页；
- 页面有多个滚动容器，需要明确选择当前活动目标；
- 需要统一处理多个设备，而平台默认行为无法满足一致性要求。

即使自定义，也应只针对已经确认的事件语义。对于本机 OWW211 的纵向列表，优先读取 `AXIS_VSCROLL`；只有另一个设备明确使用 `SOURCE_ROTARY_ENCODER` 且 `AXIS_SCROLL` 非零时，才为该设备增加对应分支。不要把 `AXIS_HSCROLL` 作为纵向回退值。

### 6.1 OWW211 的自定义处理原则

1. 只处理 `ACTION_SCROLL`，其余 generic motion 继续交给 `super`。
2. 先确认 `AXIS_VSCROLL` 非零，并确认当前 target 是实际可滚动的 View。
3. **物理顺时针 / 逆时针与语义校准**：手表表盘朝上、表冠在右侧，从右侧注视表冠时所见的顺/逆时针（等效于面朝表盘时从下往上为顺时针、从上往下为逆时针）。控制非典型滚动、数值、进度或缩放时，统一规定**顺时针 = 放大 / 前进 / 增加 / 变大**，**逆时针 = 缩小 / 后退 / 减少 / 变小**。请以实机旋转确认轴值符号，不要仅凭名称假设正负号。通过 `CrownDispatcher` 自定义接管 `scrollBy(0, dyPixels)` 时，正 `dyPixels` 对应增加/放大，注意避免双重取反。
4. 使用浮点余量保留小数增量，避免每条事件取整造成慢转丢步。
5. 在判断边界后再决定是否消费；没有可滚目标或已经到边界时，不要无条件吞掉事件。
6. 目标 View 切换、页面销毁或返回时清除该目标的余量。
7. 自定义层确实执行了动作才返回 `true`；不要让 Activity 和子控件同时滚动。

示例（仅用于说明结构，`findActiveScrollableView()` 和倍率必须由实际应用提供）：

```kotlin
private var fractionalPixels = 0f
private var previousTarget: View? = null
private val pixelsPerAxisUnit = 1f // OWW211 探针起点；不是通用推荐值

override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
    if (event.actionMasked != MotionEvent.ACTION_SCROLL) {
        return super.dispatchGenericMotionEvent(event)
    }

    val delta = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
    if (delta == 0f) {
        return super.dispatchGenericMotionEvent(event)
    }

    val target = findActiveScrollableView()
        ?: return super.dispatchGenericMotionEvent(event)

    if (target !== previousTarget) {
        fractionalPixels = 0f
        previousTarget = target
    }

    // 负的 VSCROLL 在本机探针上使内容向下移动；仍须在目标页面确认。
    fractionalPixels += -delta * pixelsPerAxisUnit
    val pixels = fractionalPixels.roundToInt()
    val directionProbe = if (pixels != 0) pixels else fractionalPixels
    val direction = if (directionProbe > 0f) 1 else -1

    if (!target.canScrollVertically(direction)) {
        fractionalPixels = 0f
        return super.dispatchGenericMotionEvent(event)
    }

    if (pixels == 0) {
        // 已确认目标仍可沿该方向滚动，保留小数余量并等待后续事件。
        return true
    }

    fractionalPixels -= pixels
    target.scrollBy(0, pixels)
    return true
}
```

Android API 26 及以上可以参考 `ViewConfiguration.getScaledVerticalScrollFactor()`；旧 API 要做版本判断。它只是换算参考，不会替应用确定 OWW211 的业务手感。[ViewConfiguration API](https://developer.android.com/reference/android/view/ViewConfiguration#getScaledVerticalScrollFactor())

## 7. OWW211 专项验收清单

### 7.1 旋转滚动

- [ ] 设备通过 ADB 识别为 `OWW211`，并记录 Android/build。
- [ ] 重新执行 `getevent -lp`，确认当前 `pixart_pat9125` 节点和 `REL_WHEEL`。
- [ ] 记录 `dumpsys input` 中 source 与 motion range。
- [ ] 应用前台保持稳定，滚动目标覆盖表冠指针命中位置。
- [ ] 实体表冠慢速正向旋转，记录 raw、action、source、VSCROLL 和滚动位置。
- [ ] 实体表冠慢速反向旋转，确认方向相反且没有只响应一个方向。
- [ ] 连续/快速旋转，确认没有明显丢事件、重复滚动或过度加速。
- [ ] 在列表顶部、中段、底部重复测试，确认边界不跳变。

### 7.2 页面和生命周期

- [ ] 切换到另一个滚动目标后，事件不再滚动旧目标。
- [ ] 返回页面、旋转屏幕（如设备支持）、重建 Activity 后，余量和目标状态已重置。
- [ ] 屏幕休眠再唤醒后，前台窗口和命中区域仍正确。
- [ ] 弹窗、按钮、顶部工具条出现时，确认它们是否应该接收表冠事件。
- [ ] 关闭逐条 debug 日志后再次测试，避免日志本身影响时序和布局。
- [ ] 测试前后检查 `logcat -b crash` 和 ANR 相关日志。

### 7.3 本次未验证的功能

以下内容不应从本文的旋转结论中推导：

- 表冠按压、双击、长按；
- 系统级“单击打开应用/返回”等快捷键；
- 震动反馈或机械阻尼；
- 其他 OPPO Watch 型号、其他 OWW211 固件版本或不同地区系统；
- 应用进入后台、锁屏、接听电话或系统弹层时的事件策略；
- Compose、第三方列表控件或自定义渲染引擎的默认行为。

这些功能需要单独采集事件并做应用级验收。

## 8. 常见问题

### Q1：物理上是表冠，为什么 source 是 `SOURCE_MOUSE`？

source 是 Android 对输入设备能力和解释的分类，不是硬件商品名。OWW211 当前固件把该旋转设备以 `REL_WHEEL`/鼠标类路径映射到应用，因此应用应以实际 `MotionEvent` 为准。

### Q2：为什么明明有 raw 事件，列表却不动？

按优先级检查：

1. `ACTION_SCROLL` 是否到达应用；
2. `VSCROLL` 是否非零；
3. `x/y` 是否位于滚动目标；
4. 目标是否已经到边界；
5. 状态栏/动画/弹窗是否改变了命中 View；
6. 是否同时启用了原生处理和自定义 `scrollBy`，造成竞争或重复消费。

### Q3：可以直接读取 `AXIS_SCROLL` 吗？

对本次 OWW211 旋转列表不应优先读取它，因为本次 `AXIS_SCROLL=0` 且有效值在 `AXIS_VSCROLL`。只有在另一个已测设备明确上报 `SOURCE_ROTARY_ENCODER`/`AXIS_SCROLL` 时才增加该路径。

### Q4：可以把本次发现的节点编号写进生产代码或安装脚本吗？

不可以。输入节点编号由运行时枚举决定；应用层通常不应直接依赖 Linux 节点编号，而应使用 Android 分发的 `MotionEvent` 和设备/source/轴信息。

## 9. 参考资料与配套探针

- [Android 输入架构（AOSP）](https://source.android.com/docs/core/interaction/input)
- [MotionEvent API](https://developer.android.com/reference/android/view/MotionEvent)
- [InputDevice API](https://developer.android.com/reference/android/view/InputDevice)
- [ScrollView API](https://developer.android.com/reference/android/widget/ScrollView)
- [ViewConfiguration API](https://developer.android.com/reference/android/view/ViewConfiguration)
- [Wear OS rotary input guide](https://developer.android.com/training/wearables/user-input/rotary-input)（仅作 Android 旋转输入概念参考，不能替代 OWW211 实测）

本次使用的无依赖探针、源码、构建脚本和测试证据均随适配资料一并打包；压缩包索引会说明其文件用途。

探针默认模式用于观察平台 `ScrollView`，手动模式只用于验证 Activity 层读取和 `scrollBy` 的路径。其 `1 px / axis unit` 是保守测试起点，不是 OPPO Watch 3 Pro 的官方规格或通用推荐值。
