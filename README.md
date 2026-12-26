# 吐司水晶图标包

Android 8.0 及以上，图标与导出可离线使用，无需 Root。桌面需支持第三方图标包。经典 iOS 6 拟物无高光底稿 + 确定性数学水晶高光遮罩图标包，预留「iOS 6 原版」槽位。

<!-- toast:begin -->
1.0.5 · 已适配 5,996 枚图标（常用 T1 160/160） · 覆盖 7,367 个包名 · 邮件按需适配
<!-- toast:end -->

采用常用表先行 + 邮件按需适配模式：完成常用 T1 核心定稿及来源核验即可正式发布，其余应用随用户邮件反馈持续补齐。[图标来源](design/ios6-sources.tsv)

## 使用

1. 安装后，在桌面设置中选择「吐司水晶」。
2. 默认先看「本机应用」适配状态，可替换图标（本套图标、iOS 6 原版或自选导入图）、单枚微调、重绘反馈与适配反馈，也可一键切到「全部图库」。
3. 顶部支持全局图标微调（大小、亮度、冷暖、饱和度、对比度）与系列图标，底部常驻一键导出个性版 APK（「吐司水晶 · 自选」）、五大厂商主题壳、Magisk 模块与透明 PNG 包。

匹配优先级为 `手选 > 启用系列 > iOS 6 原版 > 吐司默认`。

## 构建

检出 `pack/ios6`，准备 JDK 17、Python 3.9+、支持 WebP 的 Pillow 11+、Android SDK 36（内置 Gradle 8.14.3 wrapper）和调试密钥，运行 `./build.sh debug`。

[公共框架](framework/README.md) · [橘子 UI](https://github.com/Brhiza/orange-ui) · [图标来源](design/ios6-sources.tsv) · [第三方声明](assets/NOTICE.txt)

自有代码采用 [MIT](LICENSE) 许可。图标、商标和第三方素材除外，可选 iOS 6 原版图标版权归 Apple Inc. 及各原应用开发者所有。
