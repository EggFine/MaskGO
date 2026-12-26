<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/banner-dark.webp">
  <img src="docs/images/banner-light.webp" alt="MaskGO，Android 应用隐私保护与访问审计" width="100%">
</picture>

**简体中文** &ensp; [English](docs/i18n/README.en.md)

<a href="https://github.com/EggFine/MaskGO/releases/tag/v0.2.1-canary"><img src="docs/images/maskgo.svg" alt="MaskGO Canary 0.2.1"></a>
<img src="docs/images/android.svg" alt="Android 13+">
<a href="https://github.com/libxposed/api"><img src="docs/images/api.svg" alt="libxposed API 102"></a>
<a href="https://github.com/EggFine/shadow-ui"><img src="docs/images/shadow.svg" alt="shadow-ui 0.5.0"></a>

MaskGO 是一款 LSPosed 隐私保护模块。为每个应用单独设置位置、号码、运营商、语言和时区，在本机查看它读取了哪些信息。

**[下载](https://github.com/EggFine/MaskGO/releases)** &emsp; [快速开始](#快速开始) &emsp; [功能](#功能) &emsp; [常见问题](#常见问题) &emsp; [从源码构建](#从源码构建) &emsp; [反馈](https://github.com/EggFine/MaskGO/issues/new/choose) &emsp; [赞助](docs/support.md)

</div>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/app-dark.webp">
  <img src="docs/images/app-light.webp" alt="MaskGO 中的离线地图、分组规则和按小时汇总的访问审计" width="100%">
</picture>

<sub>截图来自模拟器。应用包名、号码和访问统计均为演示数据。</sub>

## 功能

- **独立方案**　为每个应用选择不同的隐私策略。没有独立方案的应用使用默认方案，只有 LSPosed 作用域内的应用会受到影响。
- **地区与位置**　从 20 个地区预设或 34 个城市中选择，也可以在离线地图上拖动选点。切换地区时可保留已经设置的号码和坐标。
- **替换规则**　按名称、方法或系统属性搜索。批量开关只影响当前筛选出的项目。Android 14 及以上有 8 组 41 项规则，Android 13 有 40 项。
- **访问审计**　查看最近 24 小时或 7 天的调用次数、处理结果和最近访问时间。支持按包名筛选、按应用关闭统计和单独清除记录。

### 应用能读到什么？

| 信息 | 可选策略 |
| :--- | :--- |
| 位置 | 自定义坐标、按约 1 / 5 / 10 公里网格降低精度、返回空值、禁止读取 |
| 手机号码 | 自定义号码、返回空值、禁止读取 |
| 运营商 | 使用地区方案或返回空值，可分别设置 SIM 与网络运营商名称 |
| 语言与时区 | 跟随地区预设，也可单独指定语言标签和时区 |
| 海拔与运动 | 分别隐藏高度、海平面高度、速度、方向及相应精度 |

系统拒绝号码或最后位置请求时，MaskGO 会保留拒绝结果。系统没有提供数据时，也不会凭空生成一条记录。网格大小是近似尺度，实际距离随纬度变化。

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/more-dark.webp">
  <img src="docs/images/more-light.webp" alt="为应用建立独立方案，设置 5 公里位置网格，并查看每项规则的处理结果" width="100%">
</picture>

### 只给天气应用提供大致位置

1. 在 LSPosed 中把天气应用加入 MaskGO 的作用域。
2. 在 MaskGO 的 **应用** 页点选它，复制一份独立方案。
3. 打开 **方案 → 隐私策略 → 位置**，选择 **降低精度**，再选择 **5 公里**。
4. 在 **规则** 页关闭全部规则，再单独启用 **位置** 组。确认设置已同步，强行停止天气应用并重新打开。

> [!TIP]
> 在 **审计** 页搜索天气应用的包名，就能查看它调用过哪些已选接口。删除独立方案后，该应用会重新使用默认方案。

## 快速开始

需要 **Android 13 及以上**，以及支持 **libxposed API 102** 和[远程偏好设置](https://github.com/libxposed/service)的 **LSPosed**。Canary 是预览版，建议在安装前导出已有方案。

1. 从 [GitHub Releases](https://github.com/EggFine/MaskGO/releases) 或 [LSPosed 模块仓库](https://github.com/Xposed-Modules-Repo/com.eggfine.maskgo/releases) 下载并安装签名 APK。在 LSPosed 中启用 MaskGO，只勾选需要管理的应用。默认作用域为空。
2. 打开 MaskGO，在 **设置** 页检查框架连接。首次使用时，建议先给一个应用建立独立方案。
3. 选择策略和规则。有效修改会自动保存。看到 **已同步** 后，强行停止并重新打开目标应用。

> [!IMPORTANT]
> 新方案默认启用所有可用规则。导航、叫车和运动记录可能依赖真实坐标或速度，请按需关闭对应规则。**禁止读取** 会抛出权限异常，部分应用可能因此退出。

## 常见问题

<details>
<summary><b>显示「仅本地」或「已同步」，为什么应用没有变化？</b></summary>

「仅本地」表示方案已保存在设备上，尚未连接框架。「已同步」表示框架已收到配置。请确认目标应用在作用域内、编辑的是对应方案，并且已经重启目标应用。仅在 MaskGO 中填写包名不会授予作用域。

</details>

<details>
<summary><b>审计会记录我的真实位置和号码吗？</b></summary>

不会。审计只记录包名、规则、处理结果、次数和最后时间，按小时汇总，最多保留最近 168 个小时的统计。应用没有申请联网、定位或电话权限。后台受限或进程过早退出时，部分统计可能延迟或漏记。

手动导出的方案备份不包含审计记录，但包含配置的号码、坐标和包名，请勿上传到公开 Issue。

</details>

<details>
<summary><b>会影响系统位置、实际网络或漫游资费吗？</b></summary>

MaskGO 处理作用域内选定的 Android API 读取，不修改设备的系统设置、真实 SIM、网络出口或运营商计费。原生接口和服务端记录不在覆盖范围内。详见[规则与验证范围](docs/testing.md)。

</details>

<details>
<summary><b>如何恢复应用原来的行为？</b></summary>

在 LSPosed 中移除该应用的作用域，再重启它。也可以关闭 **设置 → 启用隐私保护**，同步后重启相关应用。要排查兼容问题，可逐组开启规则。

</details>

## 从源码构建

准备 JDK 21、Android SDK Platform 37.2 和 Build Tools 37.0.0。Windows 下将 `./gradlew` 换成 `gradlew.bat`。

```sh
git clone --recurse-submodules https://github.com/EggFine/MaskGO.git
cd MaskGO
./gradlew :app:assembleDebug :app:testDebugUnitTest :shadow-ui:testDebugUnitTest
```

调试包位于 `app/build/outputs/apk/debug/app-debug.apk`。如果克隆时遗漏子模块，运行 `git submodule update --init --recursive`。自行构建的调试包无法直接覆盖不同签名的版本。维护者可参考[发布与同步流程](docs/releasing.md)。

<details>
<summary><b>组件库与验证</b></summary>

默认使用 [vendor/shadow-ui](vendor/shadow-ui) 固定的提交。本地联调可传入 `-PshadowUiPath=../shadow-ui`。界面基于 [Jetpack Compose](https://github.com/androidx/androidx)，[模块入口](app/src/main/java/com/eggfine/maskgo/hook/MaskModule.kt)使用 [libxposed](https://github.com/libxposed/api)。

在 Android 17 和 LSPosed 2.2.3 上，专用测试应用完成了 41 项逐项对照。详见[测试方法和限制](docs/testing.md)。[构建工作流](.github/workflows/build.yml)检查单元测试、Lint 和 APK 内容。

</details>

## 关于与赞助

在 **设置 → 关于 MaskGO** 里可以查看版本、开发者和组件信息，也可以直接提交问题。选择 **赞助 MaskGO**，即可通过微信支付、支付宝或币安支付 USDT 支持项目。

[查看赞助方式](docs/support.md)　赞助完全自愿，所有功能均可免费使用。

## 反馈与致谢

[报告问题](https://github.com/EggFine/MaskGO/issues/new?template=bug_report.yml)时请提供 Android、LSPosed 和 MaskGO 版本，以及能复现问题的最少规则。提交前请移除个人信息。

界面使用 [shadow-ui](https://github.com/EggFine/shadow-ui)，离线海岸线来自 [Natural Earth](https://www.naturalearthdata.com/downloads/110m-physical-vectors/110m-land/)。同系列项目还有 [HyperGO](https://github.com/EggFine/HyperGO) 和 [XGO](https://github.com/EggFine/XGO)。
