# MaskGO 发布与同步

主仓库 [EggFine/MaskGO](https://github.com/EggFine/MaskGO) 发布签名 APK、同名 SHA-256 校验文件和压缩 R8 映射。Canary、Alpha、Beta 和 RC 版本标记为预发布。LSPosed [模块仓库](https://github.com/Xposed-Modules-Repo/com.eggfine.maskgo) 仅保留模块介绍、摘要、源码链接及已验证的安装包和校验文件。

## 准备版本

1. 递增 `app/build.gradle.kts` 的 versionCode，更新 versionName、首页徽章和下载地址。例子为 `Canary 0.3.0`，对应标签 `v0.3.0-canary`。
2. 在 `docs/releases/<tag>.md` 写中英文更新说明，按需更新 [模块介绍](modules-repo.md)。构建和发布脚本会自动追加下载与校验信息。
3. 确保 main 分支的 [Build](../.github/workflows/build.yml) 检查通过。发布工具拒绝重复标签和签名证书不匹配的 APK。

## 使用本地签名包

需要 Python 3.10 及以上、已登录的 GitHub CLI 和 Android Build Tools 37.0.0。设置 `ANDROID_HOME`。在 main 最新提交上使用固定子模块构建，并用既有发布密钥签名。将签名包按 `MaskGO-Canary-0.3.0.apk` 这样的文件名放进 `dist/`，保留同一次构建的 `app/build/outputs/mapping/release/mapping.txt`。

```sh
python3 tools/release.py check
python3 tools/check_apk.py dist/MaskGO-Canary-0.3.0.apk
python3 tools/release.py prepare
python3 tools/release.py publish
python3 tools/sync_modules.py v0.3.0-canary
```

prepare 校验包名、证书、版本、模块元数据和映射 ID，生成校验文件和压缩映射。publish 再次验证并创建主仓库 Release。同步脚本下载主仓库的公开附件，核对签名及摘要，更新 LSPosed 模块页并回读验证。已发布的 APK 不会被覆盖。如需单独刷新介绍，运行 `python3 tools/sync_modules.py --metadata-only`。

## 使用 GitHub Actions

[Release](../.github/workflows/release.yml) 只从 main 手动触发。选择云端签名时，需要事先在仓库配置匹配的 `KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS` 和 `KEY_PASSWORD`。不要把密钥或口令写进代码、工作流参数或日志。

如需自动同步，另行配置仅能写入目标模块仓库内容的 `MODULES_REPO_TOKEN`。未配置时主仓库仍会发布，并提示改用本地同步。也可以单独触发 [Sync to LSPosed modules repo](../.github/workflows/sync-modules-repo.yml) 补同步。

LSPosed 侧按 APK 的版本生成普通发布标签，例如 `5-Canary_0.3.0`。模块仓库的 Description 应为 `MaskGO`。仓库更新与[目录索引](https://modules.lsposed.org/module/com.eggfine.maskgo/)的刷新时间可能不同。
