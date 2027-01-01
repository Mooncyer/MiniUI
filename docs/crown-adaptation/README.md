# Android 表冠适配资料包

本包提供通用 Android 旋转输入指南、OPPO Watch 3 Pro（OWW211）设备指南，以及 Coding Agent 专用规程和设备事实配置。

## 建议阅读顺序

1. Coding Agent 开始改代码前先读 `coding-agent-workflow.md`，遵守证据分级、项目约束和验收顺序。
2. 若目标是 OWW211，额外读 `oww211-agent-profile.md`；确认设备构建与 profile 一致后才引用其中实测值。
3. 根据任务阅读通用 Android 旋转输入指南或 OPPO Watch 3 Pro 专用指南。
4. 有设备时可用随包提供的轻量探针观察 raw/Android 输入、默认 ScrollView 与手动消费路径。

## 内容

- [android-rotary-input-guide.md](android-rotary-input-guide.md)：跨设备的 Android 输入语义、采集方法、默认处理优先级与通用验证。
- [oppo-watch-3-pro-crown-guide.md](oppo-watch-3-pro-crown-guide.md)：OWW211 设备事实、已测旋转映射、适配建议与未测范围。
- [coding-agent-workflow.md](coding-agent-workflow.md)：Coding Agent 的执行流程、禁止假设及最终报告格式。
- [oww211-agent-profile.md](oww211-agent-profile.md)：面向 Agent 的结构化设备 profile 与证据边界。
- [tools/crown-probe/](../../tools/crown-probe/)：无依赖 Android 探针的源码、构建脚本与说明。

## 证据边界

设备 profile 的数值只适用于其标明的型号与构建。raw 事件数量、Android 事件数量、控件回调数量、handled 返回值和滚动位置变化是不同指标。实体旋转已测，但表冠按压/双击等行为未测。

打包内容不依赖任何个人机器的安装目录；调试时请从运行时能力列表发现输入节点，勿固化节点编号。
