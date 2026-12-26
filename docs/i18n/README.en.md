<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="../images/banner-en-dark.webp">
  <img src="../images/banner-en-light.webp" alt="MaskGO, per-app privacy controls for Android" width="100%">
</picture>

[简体中文](../../README.md) &ensp; **English**

<a href="https://github.com/EggFine/MaskGO/releases/tag/v0.3.0-canary"><img src="../images/maskgo.svg" alt="MaskGO Canary 0.3.0"></a>
<img src="../images/android.svg" alt="Android 13+">
<a href="https://github.com/libxposed/api"><img src="../images/api.svg" alt="libxposed API 102"></a>
<a href="https://github.com/EggFine/shadow-ui"><img src="../images/shadow.svg" alt="shadow-ui 0.6.0"></a>

MaskGO is an LSPosed module for Android. See which APIs each app calls, then choose how it reads location, phone number, carrier, language and time zone.

**[Download APK](https://github.com/EggFine/MaskGO/releases/download/v0.3.0-canary/MaskGO-Canary-0.3.0.apk)** &emsp; [Release notes](https://github.com/EggFine/MaskGO/releases/tag/v0.3.0-canary) &emsp; [Get started](#get-started) &emsp; [Features](#features) &emsp; [FAQ](#faq) &emsp; [Build](#build-from-source) &emsp; [Feedback](https://github.com/EggFine/MaskGO/issues/new/choose) &emsp; [Sponsor](../support.md)

</div>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="../images/app-en-dark.webp">
  <img src="../images/app-en-light.webp" alt="MaskGO dashboard, app management and policy categories" width="100%">
</picture>

<sub>Canary 0.3.0 running on an emulator with example settings. The interface is in Simplified Chinese.</sub>

## Features

- **Home** Check framework sync, scope and today’s access counts. Open a recent app to see its history, or pause all policies and logging.
- **Apps** Find apps by name or package, filter by scope or profile, and apply a template to several apps at once. Only apps selected in LSPosed are affected.
- **Policies** Start with six data categories. Under **策略 → 高级规则** (Advanced rules), search by method or system property and switch individual rules on or off. Android 14 and later support 41 rules across eight groups. Android 13 supports 40.
- **Audit** Review calls, outcomes and last access times for the past 24 hours or seven days. Clear individual app histories on your device.
- **Settings** Inspect the connection, choose a theme and back up or restore profiles and templates.

### Choose a starting point

| Template | Effect |
| :--- | :--- |
| 仅审计 (Audit only) | Counts calls while preserving original results and exceptions |
| 基础保护 (Basic) | Returns empty phone and carrier strings and zero for numeric carrier fields |
| 位置保护 (Location) | Rounds coordinates to a roughly 5 km grid and hides altitude, speed and bearing |
| 严格保护 (Strict) | Denies line, subscription phone and last-location requests, clears carrier information and hides motion data |

Use **策略 → 另存为模板** to save your own policy. Applying a template replaces the selected rules and audit settings while preserving each profile’s phone number, coordinates and regional data. Tap **撤销** to undo the action before the next edit.

### What can an app read?

| Data | Options |
| :--- | :--- |
| Location | Use custom coordinates, reduce precision to a roughly 1, 5 or 10 km grid, return an empty result or deny the request |
| Phone number | Use a custom number, return an empty result or deny the request |
| Carrier | Choose a regional preset or return empty values. Set SIM and network operator names independently |
| Language and time zone | Use the regional defaults or enter a language tag and time zone individually |
| Altitude and motion | Hide altitude, mean sea level altitude, speed, bearing and their accuracy readings |

Under **策略 → 地区与预设资料**, pick from 20 regions and 34 cities, use the offline map or enter coordinates. For permission-protected number and last-location requests, Android's denials and missing data are preserved. Grid sizes are approximate. East–west distances vary with latitude.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="../images/more-en-dark.webp">
  <img src="../images/more-en-light.webp" alt="Templates, location precision and advanced rules" width="100%">
</picture>

### Give a weather app approximate location

1. Add the weather app to MaskGO’s scope in LSPosed. Find it by name in **应用** (Apps).
2. Tap **套用模板 → 位置保护** and confirm. This creates an independent profile and also hides motion data.
3. Under **编辑独立方案 → 位置**, choose a 1, 5 or 10 km grid. To keep motion data, choose **海拔与运动 → 原样返回**.
4. When **已同步** appears, force stop and reopen the weather app. To review calls, select it in MaskGO and tap **查看访问记录**.

> [!TIP]
> Apply the **仅审计** template to observe all supported rules. To observe only the rules already selected, turn on the **仅审计** switch in the current profile. Both options let the app receive original results.

## Get started

You need **Android 13 or later** and **LSPosed with libxposed API 102** and [remote preferences](https://github.com/libxposed/service). Canary builds are previews. Back up any existing profiles before installing.

1. Install the signed APK from [GitHub Releases](https://github.com/EggFine/MaskGO/releases/tag/v0.3.0-canary) or the [LSPosed module repository](https://github.com/Xposed-Modules-Repo/com.eggfine.maskgo/releases/tag/5-Canary_0.3.0). A matching signature lets you update 0.2.1 in place.
2. Enable MaskGO in LSPosed. Scope starts empty. Select the apps you want to manage and check the connection on the MaskGO home screen.
3. In **应用**, select an app and apply a template or edit its profile. Apps without independent profiles follow the default. Once **已同步** (Synced) appears, force stop and reopen the affected apps.

> [!IMPORTANT]
> Interfaces outside the template return their original results. Navigation, ride-hailing and fitness apps may depend on precise location. Denying requests can cause apps that do not handle permission errors to exit.

## FAQ

<details>
<summary><b>Why haven't my changes taken effect?</b></summary>

**仅本地** means your changes are stored locally while the framework is disconnected. **已同步** confirms delivery to the framework. Check the scope and the active profile, then restart the target app. Entering a package name in MaskGO does not grant scope.

</details>

<details>
<summary><b>Does the audit log contain my location or number?</b></summary>

The log keeps only the package name, rule, outcome, count and most recent access time. It retains up to 168 hourly buckets. Background restrictions or an early process exit can delay or drop records. MaskGO does not request Internet, location or phone permissions.

Backups include profiles and custom templates, with phone numbers, coordinates and package names in plain text. They exclude audit history, the master switch and LSPosed scope. Keep backups out of public issues.

</details>

<details>
<summary><b>Does MaskGO change my network, roaming charges or system settings?</b></summary>

MaskGO changes selected Android API results within scoped apps. Your actual SIM, network route and billing remain unchanged. Native interfaces and server-side records are outside its scope. See the [test coverage notes](../testing.md).

</details>

<details>
<summary><b>How do I restore normal behavior?</b></summary>

Remove the app from MaskGO's scope in LSPosed and restart it. To pause every profile, turn off **设置 → 启用策略与审计**, wait for sync and restart the affected apps.

</details>

## Build from source

Use JDK 21, Android SDK Platform 37.2 and Build Tools 37.0.0. On Windows, substitute `gradlew.bat` for `./gradlew`.

```sh
git clone --recurse-submodules https://github.com/EggFine/MaskGO.git
cd MaskGO
./gradlew :app:assembleDebug :app:testDebugUnitTest :shadow-ui:testDebugUnitTest
```

The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. If you skipped submodules, run `git submodule update --init --recursive`. A debug APK cannot update an installation signed with another key.

<details>
<summary><b>Components and verification</b></summary>

The build uses the [shadow-ui submodule](../../vendor/shadow-ui) pinned to [0.6.0](https://github.com/EggFine/shadow-ui/commit/ccb1a2b07e77b0c65e58030dd8915a5a070a1ccd) by default. To work with a sibling checkout, pass `-PshadowUiPath=../shadow-ui`. The [module entry](../../app/src/main/java/com/eggfine/maskgo/hook/MaskModule.kt) uses [libxposed](https://github.com/libxposed/api).

The [41-rule device report](../testing.md) covers Canary 0.2.0 on Android 17 with LSPosed 2.2.3. We did not repeat that device run for 0.3.0. The [build workflow](../../.github/workflows/build.yml) runs unit tests, Android Lint and APK checks.

</details>

## About and support

Open **设置 → 关于 MaskGO** (Settings → About MaskGO) to check the version, see project credits or report a bug. **赞助 MaskGO** opens the support panel for WeChat Pay, Alipay and USDT via Binance Pay.

[View sponsorship options](../support.md#support-maskgo). Sponsorship is optional. All features are free.

## Feedback and credits

When [reporting a problem](https://github.com/EggFine/MaskGO/issues/new?template=bug_report.yml), include your Android, LSPosed and MaskGO versions and the smallest set of rules needed to reproduce it. Remove personal information first.

The UI uses [shadow-ui](https://github.com/EggFine/shadow-ui) and [Jetpack Compose](https://github.com/androidx/androidx). The offline coastline comes from [Natural Earth](https://www.naturalearthdata.com/downloads/110m-physical-vectors/110m-land/). See also [HyperGO](https://github.com/EggFine/HyperGO) and [XGO](https://github.com/EggFine/XGO).
