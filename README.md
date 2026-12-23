# AuraVU — Hi-Fi 桌面拾音表 (Android)

[![Android Build & Test](https://github.com/jarod1sun/AuraVU/actions/workflows/android-build.yml/badge.svg)](https://github.com/jarod1sun/AuraVU/actions/workflows/android-build.yml)
[![Latest Release](https://img.shields.io/github/v/release/jarod1sun/AuraVU)](https://github.com/jarod1sun/AuraVU/releases)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![X Follow](https://img.shields.io/badge/X-@jarodsun-000000?logo=x)](https://x.com/jarodsun)

专为桌面 Hi-Fi（无表头解码器 / 功放系统）打造的 Android 桌面拾音仪表。实时采集麦克风音频，提供模拟 VU 表、双声道 LED 电平柱、多频段 FFT 频谱仪、ITU-R BS.1770 LUFS 响度计、复古 CRT 示波器（波形 + X-Y 立体声相位图）及综合仪表台。

---

## 运行图谱预览

### 1. 麦景图蓝 · 双声道模拟 VU 表
![AuraVU 双声道模拟 VU 表](docs/screenshots/01-vu-mcintosh.png)

### 2. 复古暖琥珀 · Hi-Fi 综合仪表台（双 VU + 20 频段 FFT）
![AuraVU Hi-Fi 综合仪表台](docs/screenshots/02-hybrid-amber.png)

### 3. VFD 荧光绿 · Hi-Fi CRT 示波器（过零触发双轨波形 + 45° X-Y 立体声相位）
![AuraVU Hi-Fi CRT 示波器](docs/screenshots/03-scope-vfd.png)

### 4. 监听暗黑 · ITU-R BS.1770 LUFS 响度计（M / S / I / True Peak / LRA）
![AuraVU LUFS 响度计](docs/screenshots/04-lufs-studio.png)

---

## 核心功能

- **实时麦克风拾音 & 一键快速校准**：
  - 基于 `AudioRecord`（44.1kHz / 16-bit PCM），支持硬件双声道立体声 (`CHANNEL_IN_STEREO`) 自动检测、单声道回退及“微差双表”模式。
  - 内置 **一键校准 0 VU**、**标定环境底噪** 及 **恢复上次校准值**，快速适配不同手机麦克风灵敏度与桌面摆位距离。
- **6 种 Hi-Fi 仪表模式**：
  1. **模拟 VU 表 (`DUAL_VU`)**：拉丝金属表框、四角螺钉、可调背光晕染、红区过载双轨、指针机械阻尼与投影、余晖残影、PEAK 指示灯及玻璃反光质感。
  2. **双声道 LED 电平柱 (`STEREO_LED`)**：36 段分格 LED，横屏自动切换机架横向宽柱，竖屏自动切换监听纵向双柱，带峰值保持与余晖淡出。
  3. **多频段 FFT 频谱仪 (`SPECTRUM`)**：2048 点 Hann 窗 Radix-2 FFT，支持 **12 / 20 / 31** 对数频段（32Hz – 16kHz），带频率标尺与峰值帽。
  4. **LUFS 响度计 (`LUFS`)**：完整 ITU-R BS.1770-4 / EBU R128 K-计权滤波，实时显示 **M / S / I / True Peak (dBTP) / LRA** 及实时滚动响度历史曲线，支持 `-14 / -16 / -23 LUFS` 目标基准。
  5. **Hi-Fi CRT 示波器 (`OSCILLOSCOPE`)**：低通触发通路 + 自适应施密特触发 + 亚采样线性插值稳像，支持**双轨波形**、**45° X-Y 立体声李萨如相位图 (Goniometer)** 及**波形 + 相位同屏**。
  6. **Hi-Fi 综合仪表台 (`HYBRID`)**：双模拟 VU 表 + 实时多频段频谱组合面板。
- **桌面长时间放置优化与晒图体验**：
  - **桌面省电模式**：自动降帧至 30fps，并在静音 3 秒后进入省电休眠（跳过重计算，有声音即瞬间唤醒）；同时按当前仪表按需计算 FFT / LUFS / 示波器，显著降低长时间放置的功耗与发热。
  - **极简纯净表盘**：一键隐藏数字读数与辅助角标，呈现纯物理表头观感。
  - **一键截图分享**：点击顶部相机图标自动隐藏控制栏，截取纯净仪表画面并调起系统分享。
  - **双层同步持久化**：原子 `fsync` 配置文件 + 同步 `SharedPreferences.commit()`，重启或杀后台不丢参数。
  - **完整横竖屏适配**：自动旋转 / 锁定横屏 / 锁定竖屏，旋转不中断拾音，默认屏幕常亮。

## 直接下载 APK（推荐）

前往本仓库的 **[Releases 页面](https://github.com/jarod1sun/AuraVU/releases)**，直接下载最新版本对应的 `AuraVU-v*.apk` 传到 Android 手机安装即可（支持 Android 8.0 / API 26 及以上）。

> **覆盖升级说明**：自 `v1.2.0` 起使用固定签名证书统一签名，后续所有版本均可直接覆盖安装并保留全部配置。

## 本地构建

```bash
# 运行 DSP、LUFS、示波器触发与持久化单元测试
./gradlew testDebugUnitTest

# 编译可安装 Release APK
./gradlew assembleRelease
```

## 作者与开源协议

- 作者：**jarod1sun** · X (Twitter): [@jarodsun](https://x.com/jarodsun)
- 协议：本项目基于 [MIT License](LICENSE) 开源；所有运行时依赖（AndroidX / Jetpack Compose / Kotlin）均为 Apache-2.0，不含任何 GPL 组件。
