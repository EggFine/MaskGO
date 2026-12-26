# 规则与验证范围

[简体中文首页](../README.md) &emsp; [English](i18n/README.en.md)

MaskGO Canary 0.2.0 在 Android 17、LSPosed 2.2.3 和 libxposed API 102 上使用专用测试应用完成了 41 项逐项验证。不同系统、应用版本和调用方式可能产生不同结果。

## 规则

| 分组 | 开关 | 方法签名 | 覆盖内容 |
| :--- | ---: | ---: | :--- |
| 电话与网络 | 9 | 13 | SIM 和网络国家码、运营商代码与名称、本机号码 |
| 订阅信息 | 7 | 10 | 国家码、显示名、号码、MCC 和 MNC |
| 网络注册信息 | 3 | 6 | 注册网络代码、长短名称和漫游状态 |
| 位置 | 4 | 4 | 经纬度、精度和最后位置 |
| 海拔与运动 | 4 | 16 | 高度、海平面高度、速度、方向及对应精度 |
| 时区 | 3 | 3 | Java、ZoneId 和 Android ICU 时区 |
| 语言与地区 | 6 | 9 | 默认语言、资源语言、应用语言、系统语言和 ICU |
| 系统属性 | 5 | 2 | 时区、语言及 SIM 和网络的 8 个属性键 |
| **合计** | **41** | **63** | Android 14 及以上 |

Android 13 不提供海平面高度和对应精度的 4 个方法，因此有 40 个开关。完整映射见[规则定义](../app/src/main/java/com/eggfine/maskgo/Rules.kt)和[方法清单](../app/src/main/java/com/eggfine/maskgo/hook/HookPlan.kt)。

## 怎么验证

- **建立对照**　先在未启用模块时记录基准，再为测试应用设置独立方案。每轮重新启动进程，核对所选入口及其他入口的变化。两个系统属性重载分别检查 8 个指定键和 1 个无关对照键，每轮共有 79 个检查点。
- **单项与组合**　56 轮测试包括 41 个单独开关、7 轮组合、4 轮交叉设置和 4 轮隐私策略。覆盖主进程和私有子进程、空号码、负坐标、权限拒绝、关闭审计及暂停保护。
- **补充验证**　37 项通过直接对照验证。其余 4 项通过 6 轮同源诊断补充核对了 3 个指定卡槽的 SIM 重载及漫游回调。普通应用无法直接反射部分系统重载。
- **权限**　测试应用没有申请定位和电话权限。系统拒绝读取时，保留拒绝结果才算通过。允许读取及空结果的处理使用合成对象单独验证。
- **审计**　次数包括系统与库的间接调用。统计仅保留包名、规则、结果、计数和最近时间，不保存原始返回值。后台限制或进程提前结束可能导致记录不完整。

本次验证不覆盖第三方应用的所有实现、原生接口、网络出口、真实跨境漫游或不同实体 SIM 的组合。

## 本地检查

仓库中包含 [JVM 测试](../app/src/test/java/com/eggfine/maskgo)、[Android 测试入口](../app/src/androidTest/java/com/eggfine/maskgo/test/MaskChecks.kt)和 [APK 检查脚本](../tools/check_apk.py)。下列命令可在完成[环境准备](../README.md#从源码构建)后运行。

```sh
./gradlew :app:testDebugUnitTest :shadow-ui:testDebugUnitTest :app:lintDebug :app:assembleRelease
python3 tools/check_apk.py app/build/outputs/apk/release/app-release-unsigned.apk
```

Android 测试使用模拟的框架边界，可在没有 LSPosed 的模拟器中运行。上面的真机验证另行完成。

<details>
<summary><b>在独立模拟器上运行 Android 测试</b></summary>

在只连接一台测试模拟器的环境中运行。调试签名无法覆盖其他签名的已有版本。

```sh
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
adb -e install -r app/build/outputs/apk/debug/app-debug.apk
adb -e install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -e shell am instrument -w com.eggfine.maskgo.test/com.eggfine.maskgo.test.MaskChecks
```

</details>

## Test coverage

On Android 17 with LSPosed 2.2.3, a dedicated test app exercised 41 rules across 63 Java method signatures. The 56 runs covered individual rules, combinations and privacy policies. Six additional diagnostic runs checked slot-specific SIM overloads and roaming callbacks. Permission denials were expected. Allowed and missing values were tested separately with synthetic inputs. Results apply to the tested APIs, device and framework version.
