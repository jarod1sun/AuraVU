# AuraVU — Hi-Fi 桌面拾音表 (Android)

[![Android Build & Test](https://github.com/jarod1sun/AuraVU/actions/workflows/android-build.yml/badge.svg)](https://github.com/jarod1sun/AuraVU/actions/workflows/android-build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

将 Android 手机变成一台精致的桌面 Hi-Fi 音频拾音电平表，实时采集麦克风音频并提供模拟 VU 表、双声道 LED 电平柱、多频段 FFT 频谱仪及综合仪表台显示。

## 核心功能

- **实时麦克风拾音**：基于 `AudioRecord`（44.1kHz / 16-bit PCM），支持硬件双声道立体声 (`CHANNEL_IN_STEREO`) 自动检测与单声道兼容回退，并提供“微差双表”模式，让单麦手机也能展现富有层次感的双指针律动；同时内置音乐演示信号便于随时调试效果。
- **4 种 Hi-Fi 仪表模式**：
  1. **模拟 VU 表 (`DUAL_VU`)**：经典金属拉丝表框、四角螺钉、可调背光晕染、红区过载刻度、指针机械阻尼与投影、峰值圆点、CLIP 指示灯及玻璃反光质感。
  2. **双声道 LED 电平柱 (`STEREO_LED`)**：36 段分格 LED，横屏采用经典 Hi-Fi 机架横向宽条，竖屏自动切换为监听级纵向双柱，带峰值保持与余晖淡出。
  3. **多频段 FFT 频谱仪 (`SPECTRUM`)**：2048 点 Hann 窗 Radix-2 FFT，支持 **12 / 20 / 31** 对数频段（32Hz – 16kHz），带频率标尺、分格发光与峰值帽。
  4. **Hi-Fi 综合仪表台 (`HYBRID`)**：双模拟 VU 表 + 实时多频段频谱组合面板。
- **全维度效果调谐台**（支持实时预览并自动持久化）：
  - **表头色彩**：6 套经典 Hi-Fi 预设（麦景图蓝、复古暖琥珀、金嗓子象牙、监听暗黑、VFD 荧光绿、赛博霓虹），以及表头底色、主电平/指针色、过载红区色、刻度文字色独立自定义，背光强度与玻璃反光开关。
  - **淡入淡出与阻尼**：Attack 淡入时间 (5–250ms)、Release 淡出时间 (60–1600ms)、余晖拖尾强度、峰值保持时长、峰值回落速度、模拟指针机械阻尼。
  - **动态范围与音频**：底噪下限 Min dB (-72 ~ -24 dB)、满度上限 Max dB (-12 ~ 0 dB)、麦克风增益 (-12 ~ +30 dB)、声道模式与多频段数量。
- **桌面模式与横竖屏支持**：
  - 完整适配 **横屏 / 竖屏**（支持自动旋转、锁定横屏、锁定竖屏），旋转屏幕不中断拾音。
  - 沉浸式全屏 + 顶部控制栏自动隐藏（轻触屏幕呼出）+ 屏幕常亮开关。

## 下载预编译 APK（GitHub Actions）

每次推送代码到 `main` 分支都会自动运行单元测试并构建 APK：
1. 打开本仓库顶部的 **Actions** 页面
2. 点击最新的 **Android Build & Test** 运行记录
3. 在页面底部 **Artifacts** 区域下载 `AuraVU-debug-apk`，解压后将 `app-debug.apk` 安装到 Android 手机即可（需 Android 8.0 / API 26 及以上）。

## 本地构建

```bash
# 运行 DSP & 阻尼引擎单元测试
./gradlew testDebugUnitTest

# 编译可安装 Debug APK
./gradlew assembleDebug
```

生成的 APK 位于：`app/build/outputs/apk/debug/app-debug.apk`

## 开源协议

本项目基于 [MIT License](LICENSE) 开源；所有运行时依赖（AndroidX / Jetpack Compose / Kotlin）均为 Apache-2.0，不含任何 GPL 组件。
