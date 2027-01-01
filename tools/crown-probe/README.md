# Crown Probe

一个无依赖的 Android 通用旋转输入探针，用于观察 `MotionEvent` 并对比系统默认 `ScrollView` 与 Activity 层手动消费模式。

## 直接安装

已构建 APK：`CrownProbe.apk`

```powershell
adb install -r CrownProbe.apk
adb shell am start -n local.crown.probe/.MainActivity
adb logcat -s CrownProbe:I
```

应用首页顶部显示最近一次 action、source、设备名称、三个滚动轴值、事件计数及滚动位置。

- 默认 `NATIVE`：将事件交给 `ScrollView` 的平台实现。
- 点击顶部单行模式按钮切换到 `MANUAL`：由 Activity 读取 `AXIS_VSCROLL`，并在需要时读取通用 `AXIS_SCROLL`，再调用 `scrollBy`。
- 探针状态区固定高度，避免高频日志文本改变屏幕中心的指针命中目标。

## 从源码构建

需要 Java 17、Android SDK Platform 31、Build Tools 34.0.0，并设置 `ANDROID_HOME` 或 `ANDROID_SDK_ROOT`：

在 PowerShell 中切换到探针源码所在目录后运行构建脚本 `build.ps1`。

脚本会在当前目录生成/替换 `CrownProbe.apk`，使用当前用户的标准 Android debug keystore 签名。

手动模式中的 `1 px / axis unit` 只是保守测试起点，不是通用推荐倍率；正式适配应先验证平台默认行为，再按设备和目标 UI 实测调节。
