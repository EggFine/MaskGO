<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/banner-dark.webp">
  <img src="docs/images/banner-light.webp" alt="MaskGO，Android 应用隐私保护与访问审计" width="100%">
</picture>

**简体中文** &ensp; [English](docs/i18n/README.en.md)

<a href="https://github.com/EggFine/MaskGO/releases/tag/v0.3.0-canary"><img src="docs/images/maskgo.svg" alt="MaskGO Canary 0.3.0"></a>
<img src="docs/images/android.svg" alt="Android 13+">
<a href="https://github.com/libxposed/api"><img src="docs/images/api.svg" alt="libxposed API 102"></a>
<a href="https://github.com/EggFine/shadow-ui"><img src="docs/images/shadow.svg" alt="shadow-ui 0.6.0"></a>

MaskGO 是一款 LSPosed 隐私保护模块。先查看应用调用了哪些接口，再按应用设置位置、号码、运营商、语言和时区。

**[下载 APK](https://github.com/EggFine/MaskGO/releases/download/v0.3.0-canary/MaskGO-Canary-0.3.0.apk)** &emsp; [更新说明](https://github.com/EggFine/MaskGO/releases/tag/v0.3.0-canary) &emsp; [快速开始](#快速开始) &emsp; [功能](#功能) &emsp; [常见问题](#常见问题) &emsp; [构建](#从源码构建) &emsp; [反馈](https://github.com/EggFine/MaskGO/issues/new/choose) &emsp; [赞助](docs/support.md)

</div>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/app-dark.webp">
  <img src="docs/images/app-light.webp" alt="MaskGO 首页、应用管理与分类策略" width="100%">
</picture>

<sub>Canary 0.3.0 模拟器截图。界面中的应用与配置仅作演示。</sub>

## 功能

- **首页**　查看框架同步状态、作用域内的应用数和今日访问统计。点开最近访问即可查看单个应用的明细。总开关可以一起暂停策略和审计。
- **应用**　按名称或包名搜索，按作用域或独立方案筛选。可多选应用套用模板，也可以恢复默认方案。只有在 LSPosed 中勾选的应用才受影响。
- **策略**　按六类数据调整处理方式。打开「高级规则」可按方法名或系统属性搜索，逐项控制 8 组规则。Android 14 及以上有 41 项，Android 13 有 40 项。
- **审计**　按应用查看最近 24 小时或 7 天的调用次数、结果和最近访问时间。统计留在本机，可单独清除。
- **设置**　查看框架连接、切换外观、导出或恢复方案和自定义模板。

### 先选模板，再按需调整

| 模板 | 应用读到什么 |
| :--- | :--- |
| 仅审计 | 保留系统返回值和异常，只统计访问 |
| 基础保护 | 号码和运营商文字留空，运营商数字字段返回零 |
| 位置保护 | 位置按约 5 公里网格取整，隐藏海拔、速度和方向 |
| 严格保护 | 拒绝本机号码、订阅号码请求及最后位置请求，清空运营商信息并隐藏运动数据 |

点「策略 → 另存为模板」可复用自己的规则和处理方式。套用模板会替换所选规则和审计设置，保留各应用已有的号码、坐标和地区资料。可在下一次修改前点「撤销」。

### 应用能读到什么？

| 信息 | 可选策略 |
| :--- | :--- |
| 位置 | 自定义坐标、按约 1 / 5 / 10 公里网格降低精度、返回空值、禁止读取 |
| 手机号码 | 自定义号码、返回空值、禁止读取 |
| 运营商 | 使用地区方案或返回空值，可分别设置 SIM 与网络运营商名称 |
| 语言与时区 | 跟随地区预设，也可单独指定语言标签和时区 |
| 海拔与运动 | 分别隐藏高度、海平面高度、速度、方向及相应精度 |

「策略 → 地区与预设资料」提供 20 个地区和 34 个城市，可在离线地图上选点或输入坐标。系统拒绝号码或最后位置请求时，MaskGO 会保留拒绝结果。系统没有提供数据时，也不会凭空生成一条记录。网格大小是近似尺度，实际距离随纬度变化。

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/more-dark.webp">
  <img src="docs/images/more-light.webp" alt="切换策略模板、设置位置精度与调整高级规则" width="100%">
</picture>

### 给天气应用提供大致位置

1. 在 LSPosed 中勾选天气应用，打开 MaskGO，在「应用」中按名称找到它。
2. 点「套用模板 → 位置保护」，确认后即建立独立方案。这个模板还会隐藏海拔、速度和方向。
3. 如需调整网格，点「编辑独立方案 → 位置」，选择 1、5 或 10 公里。需要保留运动信息时，把「海拔与运动」改为「原样返回」。
4. 看到「已同步」后，强行停止天气应用并重新打开。回到 MaskGO，点「应用 → 天气应用 → 查看访问记录」。

> [!TIP]
> 想先了解应用读取了什么，可以直接套用「仅审计」模板。若只想观察已选接口，在该方案里打开「仅审计」开关即可。两种方式都会让应用收到原始结果。

## 快速开始

需要 **Android 13 及以上**，以及支持 **libxposed API 102** 和[远程偏好设置](https://github.com/libxposed/service)的 **LSPosed**。Canary 是预览版，建议在安装前导出已有方案。

1. 从 [GitHub Releases](https://github.com/EggFine/MaskGO/releases/tag/v0.3.0-canary) 或 [LSPosed 模块仓库](https://github.com/Xposed-Modules-Repo/com.eggfine.maskgo/releases/tag/5-Canary_0.3.0) 下载安装签名 APK。同签名的 0.2.1 可直接覆盖安装。
2. 在 LSPosed 中启用 MaskGO，只勾选要管理的应用。默认作用域为空。打开 MaskGO，确认首页的框架连接状态。
3. 在「应用」中选择目标，套用模板或编辑独立方案。未单独配置的应用跟随默认方案。确认「已同步」后，强行停止并重新打开相关应用。

> [!IMPORTANT]
> 套用模板会放行模板未选中的接口。导航、叫车和运动记录可能依赖精确位置。禁止读取会抛出权限异常，部分应用可能因此退出。

## 常见问题

<details>
<summary><b>显示「仅本地」或「已同步」，为什么应用没有变化？</b></summary>

「仅本地」表示方案已保存在设备上，尚未连接框架。「已同步」表示框架已收到配置。请确认目标应用在作用域内、编辑的是对应方案，并且已经重启目标应用。仅在 MaskGO 中填写包名不会授予作用域。

</details>

<details>
<summary><b>审计会记录我的真实位置和号码吗？</b></summary>

不会。审计只记录包名、规则、处理结果、次数和最后时间，按小时汇总，最多保留最近 168 个小时的统计。应用没有申请联网、定位或电话权限。后台受限或进程过早退出时，部分统计可能延迟或漏记。

手动导出的备份包含默认方案、独立方案和自定义模板，不含访问记录、总开关或 LSPosed 作用域。文件里有明文号码、坐标和包名，请勿上传到公开 Issue。

</details>

<details>
<summary><b>会影响系统位置、实际网络或漫游资费吗？</b></summary>

MaskGO 处理作用域内选定的 Android API 读取，不修改设备的系统设置、真实 SIM、网络出口或运营商计费。原生接口和服务端记录不在覆盖范围内。详见[规则与验证范围](docs/testing.md)。

</details>

<details>
<summary><b>如何恢复应用原来的行为？</b></summary>

在 LSPosed 中移除该应用的作用域，再重启它。也可以关闭 **设置 → 启用策略与审计**，同步后重启相关应用。要排查兼容问题，可逐组开启规则。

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

默认使用 [vendor/shadow-ui](vendor/shadow-ui) 固定的 [shadow-ui 0.6.0](https://github.com/EggFine/shadow-ui/commit/ccb1a2b07e77b0c65e58030dd8915a5a070a1ccd)。本地联调可传入 `-PshadowUiPath=../shadow-ui`。界面基于 [Jetpack Compose](https://github.com/androidx/androidx)，[模块入口](app/src/main/java/com/eggfine/maskgo/hook/MaskModule.kt)使用 [libxposed](https://github.com/libxposed/api)。

[41 项真机对照记录](docs/testing.md)对应 Canary 0.2.0、Android 17 和 LSPosed 2.2.3。Canary 0.3.0 未重复这组真机测试。[构建工作流](.github/workflows/build.yml)检查单元测试、Lint 和 APK 内容。

</details>

## 关于与赞助

在 **设置 → 关于 MaskGO** 里可以查看版本、开发者和组件信息，也可以直接提交问题。选择 **赞助 MaskGO**，即可通过微信支付、支付宝或币安支付 USDT 支持项目。

[查看赞助方式](docs/support.md)　赞助完全自愿，所有功能均可免费使用。

## 反馈与致谢

[报告问题](https://github.com/EggFine/MaskGO/issues/new?template=bug_report.yml)时请提供 Android、LSPosed 和 MaskGO 版本，以及能复现问题的最少规则。提交前请移除个人信息。

界面使用 [shadow-ui](https://github.com/EggFine/shadow-ui)，离线海岸线来自 [Natural Earth](https://www.naturalearthdata.com/downloads/110m-physical-vectors/110m-land/)。同系列项目还有 [HyperGO](https://github.com/EggFine/HyperGO) 和 [XGO](https://github.com/EggFine/XGO)。
