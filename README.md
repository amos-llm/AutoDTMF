# AutoDTMF

适用于 Android 12+ 的纯后台自动接听并发送标准 DTMF 按键的应用。

## 核心特点

- **保留系统原生电话**：通过 `CompanionDeviceManager`（`DEVICE_PROFILE_WATCH`）关联任意已配对的蓝牙设备获取 `MANAGE_ONGOING_CALLS` 权限，以非 UI 模式绑定 `InCallService`，不替换系统默认电话应用，原生通话界面与系统通话功能均不受影响。
- **纯后台标准 DTMF**：直接调用 `Call.answer()` 与 `Call.playDtmfTone()` / `stopDtmfTone()`，不依赖亮屏、麦克风或扬声器。
- **灵活规则配置**：支持多个号码前缀（自动兼容 `+86` / `0` 前缀与空格横杠）、接听延迟、接通后发键延迟、单键/多键、按键时长、自动挂断与实时日志查看。

## 编译安装

1. 使用 **Android Studio** 打开 `C:\Users\yang\AutoDTMF`。
2. 等待 Gradle Sync 完成（Gradle 9.6 / AGP 9.5 / Compile SDK 37）。
3. 连接手机（开启 USB 调试或无线调试）直接运行，或通过 `Build -> Build APK(s)` 生成 APK 安装。

## 首次配置步骤

1. 打开 **AutoDTMF**。
2. 在「伴侣设备与权限状态」卡片中选择一个已配对的蓝牙设备并确认系统授权弹窗。
3. 确认 **「通话控制权限 (MANAGE_ONGOING_CALLS)」** 变为绿色「已授权」。
4. 点击 **「设为电池『不受限制』」**，防止系统后台休眠。
5. 核对规则（默认前缀 `0213834`，接通后延迟 `3500ms` 发送按键 `1`），点击 **「保存规则」** 并保持顶部总开关开启。
