# 吐司方物图标包

Android 8.0 及以上，图标与导出可离线使用，无需 Root。桌面需支持第三方图标包。吐司方物将每枚图标打造成统一超椭圆（圆角约 24%）的精致微缩实物与包装，严格正视、柔和左上棚拍光、真实克制材质、零外部投影与零文字。可与吐司拟物、吐司方糖、吐司像素、吐司流光、吐司轻拟物、吐司玻璃同时安装。

<!-- toast:begin -->
0.1.0-dev · 已适配 301 枚图标（常用 T1 160/160） · 覆盖 922 个包名 · 邮件按需适配
<!-- toast:end -->

[吐司拟物](https://github.com/Brhiza/tusi-icons/tree/pack/toast) · [吐司方糖](https://github.com/Brhiza/tusi-icons/tree/pack/sugar) · [吐司像素](https://github.com/Brhiza/tusi-icons/tree/pack/voxel) · [吐司流光](https://github.com/Brhiza/tusi-icons/tree/pack/flow) · [吐司轻拟物](https://github.com/Brhiza/tusi-icons/tree/pack/light) · [吐司玻璃](https://github.com/Brhiza/tusi-icons/tree/pack/glass) · [吐司方物](https://github.com/Brhiza/tusi-icons/tree/pack/fangwu) · [图标包下载](https://tusi.cc/download)

采用常用核心先行 + 邮件按需适配模式：完成常用 T1 核心定稿及来源核验即可正式发布，其余应用按用户邮件反馈持续增补。[图标来源](design/fangwu-sources.tsv)

## 使用

1. 安装后，在桌面设置中选择「吐司方物」。
2. 「本机」页展示已安装应用的适配状态，可替换图标（本套图标或自选导入图）、单枚微调、重绘反馈与适配反馈。
3. 「导出」页支持设置统一「图标底板」（曜石暗 / 浅混搭 / 液态玻璃 / 清透原彩 4 套预设及纯白 / 柔灰 / 柔彩兼容项，可调圆角、超椭圆连续曲率、玻璃光学、配色、明度反差、柔光落影、前景材质、图标大小、边距与适用来源）、全局图标微调与系列图标，并可导出个性版 APK（「吐司方物 · 自选」）、五大厂商主题壳、Magisk 模块与透明 PNG 包。

匹配优先级为 `手选 > 启用系列 > 吐司默认`。

## 构建

检出 `pack/fangwu`，准备 JDK 17、Python 3.9+、支持 WebP 的 Pillow 11+、Android SDK 36（内置 Gradle 8.14.3 wrapper）和调试密钥，运行 `./build.sh debug`。

[公共框架](framework/README.md) · [橘子 UI](https://github.com/Brhiza/orange-ui) · [图标来源](design/fangwu-sources.tsv) · [第三方声明](assets/NOTICE.txt)

自有代码采用 [MIT](LICENSE) 许可。图标、商标和第三方素材除外。
