# AuraVU — Hi-Fi 桌面拾音表 (Android)

[![Android Build & Test](https://github.com/jarod1sun/AuraVU/actions/workflows/android-build.yml/badge.svg)](https://github.com/jarod1sun/AuraVU/actions/workflows/android-build.yml)
[![Latest Release](https://img.shields.io/github/v/release/jarod1sun/AuraVU)](https://github.com/jarod1sun/AuraVU/releases)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

专为桌面 Hi-Fi（无表头解码器 / 功放系统）打造的 Android 桌面拾音仪表，实时采集麦克风音频，提供模拟 VU 表、双声道 LED 电平柱、多频段 FFT 频谱仪、ITU-R BS.1770 LUFS 响度计、经典 CRT 示波器（波形 + X-Y 立体声相位图）及综合仪表台。

## 核心功能

- **实时麦克风拾音**：基于 `AudioRecord`（44.1kHz / 16-bit PCM），支持硬件双声道立体声 (`CHANNEL_IN_STEREO`) 自动检测与单声道兼容回退，并提供“微差双表”模式；内置音乐演示信号便于随时调试效果。
- **6 种 Hi-Fi 仪表模式**：
  1. **模拟 VU 表 (`DUAL_VU`)**：经典金属拉丝表框、四角螺钉、可调背光晕染、红区过载刻度、指针机械阻尼与投影、峰值圆点、CLIP 指示灯及玻璃反光质感。
  2. **双声道 LED 电平柱 (`STEREO_LED`)**：36 段分格 LED，横屏采用经典 Hi-Fi 机架横向宽条，竖屏自动切换为监听级纵向双柱，带峰值保持与余晖淡出。
  3. **多频段 FFT 频谱仪 (`SPECTRUM`)**：2048 点 Hann 窗 Radix-2 FFT，支持 **12 / 20 / 31** 对数频段（32Hz – 16kHz），带频率标尺、分格发光与峰值帽。
  4. **LUFS 响度计 (`LUFS`)**：完整实现 ITU-R BS.1770-4 / EBU R128 K-计权滤波，实时显示 **Momentary (M, 400ms)**、**Short-Term (S, 3s)**、**Integrated (I, 双门限积分)**、**True Peak (dBTP)** 与 **响度动态范围 (LRA)**，配备目标响度基准线（`-14 / -16 / -23 LUFS`）与实时滚动响度历史曲线。
  5. **Hi-Fi 示波器 (`OSCILLOSCOPE`)**：复古荧光 CRT 风格，支持上升沿过零触发稳定的**双轨时域波形**、45° 旋转经典广播/麦景图风格 **X-Y 立体声李萨如相位图 (Goniometer)**，以及**波形 + 相位同屏**模式；支持时基窗口与垂直倍率调节。
  6. **Hi-Fi 综合仪表台 (`HYBRID`)**：双模拟 VU 表 + 实时多频段频谱组合面板。
- **全维度效果调谐台**（支持实时预览并自动持久化）：
  - **表头色彩**：6 套经典 Hi-Fi 预设（麦景图蓝、复古暖琥珀、金嗓子象牙、监听暗黑、VFD 荧光绿、赛博霓虹）+ 表头底色、主电平/指针色、过载红区色、刻度文字色独立自定义，背光强度与玻璃反光开关。
  - **淡入淡出与阻尼**：Attack 淡入时间 (5–250ms)、Release 淡出时间 (60–1600ms)、余晖拖尾强度、峰值保持时长、峰值回落速度、模拟指针机械阻尼。
  - **动态范围与音频**：底噪下限 Min dB (-72 ~ -24 dB)、满度上限 Max dB (-12 ~ 0 dB)、麦克风增益 (-12 ~ +30 dB)、LUFS 目标基准、示波器模式/时基/增益、声道模式与频段数量。
- **桌面模式、关于页与横竖屏支持**：
  - 完整适配 **横屏 / 竖屏**（支持自动旋转、锁定横屏、锁定竖屏），旋转屏幕不中断拾音。
  - 沉浸式全屏 + 顶部控制栏自动隐藏（轻触屏幕呼出）+ 屏幕常亮开关。
  - 内置 **关于与使用说明**（点击顶部 `i` 图标或调谐台 `i` 图标），提供各仪表操作指南、当前版本号及 GitHub 项目 / Releases 直达入口。

## 直接下载 APK（推荐）

前往本仓库的 **[Releases 页面](https://github.com/jarod1sun/AuraVU/releases)**，直接下载最新版本对应的 `AuraVU-v*.apk` 传到 Android 手机安装即可（支持 Android 8.0 / API 26 及以上）。

> **关于覆盖升级签名说明**：从 `v1.2.0` 起，项目已使用固定签名证书（`app/signing/auravu-debug.jks`）进行统一签名，后续任意新版本均可直接覆盖升级并保留所有调谐配置；如果您此前安装了 `v1.0.0` 或 `v1.1.0`，首次升级至 `v1.2.0` 时请先卸载旧版一次，之后即可永久无缝覆盖升级。

## 本地构建

```bash
# 运行 DSP、LUFS 与阻尼引擎单元测试
./gradlew testDebugUnitTest

# 编译可安装 Debug APK
./gradlew assembleDebug
```

## 开源协议

本项目基于 [MIT License](LICENSE) 开源；所有运行时依赖（AndroidX / Jetpack Compose / Kotlin）均为 Apache-2.0，不含任何 GPL 组件。
