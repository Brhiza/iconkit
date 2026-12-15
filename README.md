# 吐司拟物图标包

Android 8.0 及以上，离线使用，无需 Root。桌面需支持第三方图标包。

<!-- toast:begin -->
[下载 1.9.3](https://github.com/Brhiza/iconkit/releases/tag/toast-v1.9.3) · 2,929 枚图标 · 3,644 个包名
<!-- toast:end -->

## 使用

1. 安装后，在桌面设置中选择「吐司拟物」。
2. 想换单个图标或调整滤镜，打开「自选适配」并保存。导出个性版 APK，安装后在桌面选择「吐司 · 自选」。
3. 使用系统主题时，导出对应格式，在支持的工具中导入并混搭「图标」。支持 ITZ、MTZ、HWT、HNT、THEME 和透明 PNG 压缩包。厂商导入能力因系统版本而异。vivo 的 ITZ 导出仍属实验功能，iQOO 11S 的 i主题 11.5.5.0 实测未识别本地 ITZ，第三方工具能否应用取决于系统版本。默认 320 px 留边，兼容模式为 192 px。

图标未生效时，可在「自选适配 → 适配反馈」预览并提交所选应用的信息。自选包和反馈文件包含应用信息，请勿公开上传。

## 构建

检出 `pack/toast`，准备 JDK 17、Python 3.9+、Android SDK 35、Build Tools 37.0.0 和 Android 调试密钥，运行 `./build.sh debug`。产物在 `dist/`，调试版无法覆盖正式版。

[公共框架](framework/README.md) · [图标来源](design/sources.tsv) · [第三方声明](assets/NOTICE.txt)

自有代码采用 [MIT](LICENSE) 许可。图标、商标和第三方素材除外，锤子原版图标版权归锤子科技所有。
