# OWW211 设备配置：Coding Agent 参考

> **用途**：为 Coding Agent 提供 OPPO Watch 3 Pro（OWW211）当前已测设备的事实基线。它不是 Android API 合同，也不是其他 OPPO Watch 型号或固件的保证。应用适配前仍须核对当前目标设备。

## 机器可读摘要

```yaml
profile_id: oppo-watch-3-pro-oww211
product_name: OPPO Watch 3 Pro # 用户确认的商品名
model: OWW211
manufacturer: OPPO
android_release: "11"
api_level: 30
build: OWW211_11_A.142
display_px: [378, 496]
density_dpi: 320

observed_rotary_device:
  name: pixart_pat9125
  linux_event_class: EV_REL
  linux_code: REL_WHEEL
  android_source_hex: "0x00002002"
  android_source_name: SOURCE_MOUSE
  android_action: ACTION_SCROLL
  android_nonzero_axis: AXIS_VSCROLL
  other_observed_axes:
    AXIS_SCROLL: 0
    AXIS_HSCROLL: 0
  device_motion_range:
    AXIS_VSCROLL: [-1.0, 1.0]

not_observed_in_this_test:
  - SOURCE_ROTARY_ENCODER
  - crown_press_or_double_press
  - crown_long_press
  - system_shortcuts
```

## 证据与置信边界

### 设备属性

- **[实测]** ADB 设备标识、系统属性和窗口管理查询报告型号 `OWW211`、Android 11/API 30、构建 `OWW211_11_A.142`、显示 378×496 px、density 320 dpi。
- **[用户确认]** 该型号对应 OPPO Watch 3 Pro。商品名本身不决定 Android 输入 source。
- **[实测]** 输入能力列表中存在名为 `pixart_pat9125` 的 `EV_REL/REL_WHEEL` 设备；Android 输入信息将其报告为 `SOURCE_MOUSE` 类，source 为 `0x00002002`，VSCROLL motion range 为 -1..1。
- **[实测]** 实体表冠旋转进入探针时产生 `ACTION_SCROLL`，有效轴为 `AXIS_VSCROLL`。轴值有正负和小数；`AXIS_SCROLL`、`AXIS_HSCROLL` 在本次采样中为 0。
- **[限制]** Linux 设备节点编号是运行时枚举信息，profile 不保存固定编号。Agent 如需查看 raw input，应先运行能力枚举命令并按设备名/能力识别当前节点。

### 固定布局下的 120 秒实体采集

- raw `REL_WHEEL`：156 条，采样值范围 -2..+2；这是该次旋转片段的统计值，不是每格规格。
- Android `ACTION_SCROLL`：156 条，source 均为 `0x2002`；VSCROLL 样本范围约 -8..+8，正向/负向都有。
- `ScrollView.onGenericMotionEvent` 的 before 日志：156 条，说明所有这批事件都到达该滚动目标。
- `SCROLLED` 位置变化回调：134 次；最终位置回到顶部 `Y=0`，因为用户做了正反方向操作。
- crash buffer：采集后无崩溃记录。

**重要计数区别**：到达 `ScrollView` 不等于该回调每次都返回 `handled=true`，也不等于每条输入都产生一次位置变化。Agent 的报告应分开写 raw 事件、应用事件、目标回调、handled 返回和位置变化计数。

固定布局前的探针曾因动态状态文本增长而改变指针下方的 View，出现事件“中断”的假象。之后固定状态区并重新进行实体测试，平台 `ScrollView` 有正常的位置变化。因此不要把早期错误布局当成该设备不支持原生滚动的证据。

## 面向适配的决策

1. 对该 profile 的纵向滚动，先让标准滚动容器处理 `ACTION_SCROLL/AXIS_VSCROLL`。
2. 只有目标应用经实测无法满足需求时，再在应用层自定义；不需要为了物理表冠而强行要求 `SOURCE_ROTARY_ENCODER`。
3. 不要将 `AXIS_SCROLL` 或 `AXIS_HSCROLL` 当作本机 VSCROLL 的无条件回退轴。
4. 观察正反旋转时页面的实际运动来定方向；source 值的正负不能替代 UI 方向验收。
5. `1 px / axis unit` 只是在配套探针手动模式中的保守验证起点；它不是 OPPO 规格、平台常数或产品建议值。
6. 如果应用接管事件，先确认 target、边界、嵌套滚动、余量生命周期和是否发生双重消费。

## 明确未验证

本 profile 只覆盖当前设备上的**实体旋转滚动**，未覆盖：

- 表冠按压、双击、长按及所有系统级快捷键；
- 其他 OPPO Watch 型号、其他 OWW211 软件版本或地区版本；
- Compose、第三方/自定义滚动控件；
- 后台、锁屏、系统弹层、电话场景中的输入策略；
- 震动反馈、机械阻尼及具体业务 app 的交互体验。

如果目标设备的型号或构建不同，先复核设备 profile，不要自动套用上述 source、轴、范围或倍率。

## 配套材料

包内另有通用适配指南、设备专用指南、探针 APK/源码/构建脚本，以及 raw 输入、应用日志与截图证据。使用证据时应关注同一测试窗口，避免把不同轮次的累计计数互相比较。
