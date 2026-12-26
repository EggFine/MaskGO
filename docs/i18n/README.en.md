<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="../images/banner-en-dark.webp">
  <img src="../images/banner-en-light.webp" alt="MaskGO, per-app privacy controls for Android" width="100%">
</picture>

[简体中文](../../README.md) &ensp; **English**

<a href="https://github.com/EggFine/MaskGO/releases/tag/v0.2.1-canary"><img src="../images/maskgo.svg" alt="MaskGO Canary 0.2.1"></a>
<img src="../images/android.svg" alt="Android 13+">
<a href="https://github.com/libxposed/api"><img src="../images/api.svg" alt="libxposed API 102"></a>
<a href="https://github.com/EggFine/shadow-ui"><img src="../images/shadow.svg" alt="shadow-ui 0.5.0"></a>

MaskGO is an LSPosed module for Android. Choose what each app can read about your location, phone number, carrier, language and time zone. Review access counts on your device.

**[Download](https://github.com/EggFine/MaskGO/releases)** &emsp; [Get started](#get-started) &emsp; [Features](#features) &emsp; [FAQ](#faq) &emsp; [Build from source](#build-from-source) &emsp; [Feedback](https://github.com/EggFine/MaskGO/issues/new/choose) &emsp; [Sponsor](../support.md)

</div>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="../images/app-en-dark.webp">
  <img src="../images/app-en-light.webp" alt="Offline location picker, privacy rules and the hourly access chart" width="100%">
</picture>

<sub>The current app interface is in Simplified Chinese. These emulator screenshots use sample apps, phone numbers and activity counts.</sub>

## Features

- **App profiles** Give an app its own settings or let it use the default profile. Only apps selected in LSPosed are affected.
- **Location** Pick one of 20 regional presets or 34 cities, enter coordinates or tap the offline map. Keep the current phone number and coordinates when switching regions if you prefer.
- **Rules** Search by name, method or system property. Bulk actions apply to the filtered list. Android 14 and later support 41 rules in eight groups. Android 13 supports 40.
- **Access history** Review activity over the last 24 hours or seven days. Filter by package name, turn off recording per profile or clear one app's history.

### What can an app read?

| Data | Options |
| :--- | :--- |
| Location | Use custom coordinates, reduce precision to a roughly 1, 5 or 10 km grid, return an empty result or deny the request |
| Phone number | Use a custom number, return an empty result or deny the request |
| Carrier | Choose a regional preset or return empty values. Set SIM and network operator names independently |
| Language and time zone | Use the regional defaults or enter a language tag and time zone individually |
| Altitude and motion | Hide altitude, mean sea level altitude, speed, bearing and their accuracy readings |

For permission-protected number and last-location requests, Android's denials and missing data are preserved. Grid sizes are approximate. East–west distances vary with latitude.

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="../images/more-en-dark.webp">
  <img src="../images/more-en-light.webp" alt="App-specific profiles, the 5 km location option and per-rule access details" width="100%">
</picture>

### Give a weather app approximate location

1. Select the weather app in MaskGO's LSPosed scope.
2. In **应用** (Apps), select the app to create an independent copy of the default profile.
3. Open **方案 → 隐私策略 → 位置** and select **降低精度** (Reduce precision), then choose **5 公里**.
4. In **规则** (Rules), turn off all rules and enable just the location group. Once the framework has received the changes, force stop and reopen the weather app.

> [!TIP]
> To review calls to selected APIs, search for the package name in **审计** (Access history). Removing a custom profile restores the default settings for that app.

## Get started

You need **Android 13 or later** and **LSPosed with libxposed API 102** and [remote preferences](https://github.com/libxposed/service). Canary builds are previews. Back up any existing profiles before installing.

1. Install the signed APK from [GitHub Releases](https://github.com/EggFine/MaskGO/releases) or the [LSPosed module repository](https://github.com/Xposed-Modules-Repo/com.eggfine.maskgo/releases), then enable MaskGO in LSPosed. The scope starts empty. Select only the apps you want to manage.
2. Open **设置** (Settings) to check the framework connection. Start with an independent profile for one app.
3. Pick a policy and enable the rules you need. Changes save automatically. After **已同步** (Synced) appears, force stop the target app and reopen it.

> [!IMPORTANT]
> All available rules start enabled in a new profile. Navigation, ride-hailing and fitness apps may depend on accurate location or speed. Denying a request can cause apps that do not handle permission errors to exit.

## FAQ

<details>
<summary><b>Why haven't my changes taken effect?</b></summary>

**仅本地** means your changes are stored locally while the framework is disconnected. **已同步** confirms delivery to the framework. Check the scope and the active profile, then restart the target app. Entering a package name in MaskGO does not grant scope.

</details>

<details>
<summary><b>Does the audit log contain my location or number?</b></summary>

The log keeps only the package name, rule, outcome, count and most recent access time. It retains up to 168 hourly buckets. Background restrictions or an early process exit can delay or drop records. MaskGO does not request Internet, location or phone permissions.

A manual backup excludes audit history but contains the configured phone numbers, coordinates and package names in plain text. Keep backups out of public issues.

</details>

<details>
<summary><b>Does MaskGO change my network, roaming charges or system settings?</b></summary>

MaskGO changes selected Android API results within scoped apps. Your actual SIM, network route and billing remain unchanged. Native interfaces and server-side records are outside its scope. See the [test coverage notes](../testing.md).

</details>

<details>
<summary><b>How do I restore normal behavior?</b></summary>

Remove the app from MaskGO's scope in LSPosed and restart it. To pause every profile, turn off **设置 → 启用隐私保护**, wait for sync and restart the affected apps.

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

The build uses the pinned [shadow-ui submodule](../../vendor/shadow-ui) by default. To work with a sibling checkout, pass `-PshadowUiPath=../shadow-ui`. The [module entry](../../app/src/main/java/com/eggfine/maskgo/hook/MaskModule.kt) uses [libxposed](https://github.com/libxposed/api).

We tested the 41 rules individually with a dedicated test app on Android 17 and LSPosed 2.2.3. The [build workflow](../../.github/workflows/build.yml) runs unit tests, Android Lint and APK checks.

</details>

## About and support

Open **设置 → 关于 MaskGO** (Settings → About MaskGO) to check the version, see project credits or report a bug. **赞助 MaskGO** opens the support panel for WeChat Pay, Alipay and USDT via Binance Pay.

[View sponsorship options](../support.md#support-maskgo). Sponsorship is optional. All features are free.

## Feedback and credits

When [reporting a problem](https://github.com/EggFine/MaskGO/issues/new?template=bug_report.yml), include your Android, LSPosed and MaskGO versions and the smallest set of rules needed to reproduce it. Remove personal information first.

The UI uses [shadow-ui](https://github.com/EggFine/shadow-ui) and [Jetpack Compose](https://github.com/androidx/androidx). The offline coastline comes from [Natural Earth](https://www.naturalearthdata.com/downloads/110m-physical-vectors/110m-land/). See also [HyperGO](https://github.com/EggFine/HyperGO) and [XGO](https://github.com/EggFine/XGO).
