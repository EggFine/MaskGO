# 首页图片

`screens/` 下的 12 张截图来自 Android 模拟器，使用虚构应用和示例数据。保持文件名不变，替换对应主题的 720 × 1560 PNG 即可更新界面预览。

在仓库根目录运行以下命令，需要 Node.js 和 Chrome。渲染器从应用的 `orbit.xml` 读取图标路径，使用本机字体离线绘制横幅和截图组。中文字体优先使用 Noto Sans SC。可通过环境变量 `CHROME` 指定浏览器可执行文件。

```sh
node docs/design/render.mjs
```

生成的中英文 WebP 图片位于 [docs/images](../images)。仅更新横幅时可追加 `--banner-only`。
