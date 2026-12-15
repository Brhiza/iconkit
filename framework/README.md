# IconKit

Android 图标包的公共代码。完整客户端、图标与构建脚本见 [pack/toast](https://github.com/Brhiza/iconkit/tree/pack/toast)。main 只维护公共模块，不能单独生成客户端 APK。从 main 向图标包分支合并更新，公共修复在 main 提交。

## Java 核心

PackMapping 合并内置 appfilter、可见入口和手选覆盖，输出文本与二进制 XML。ApkV2Signer 用调用方提供的 RSA 密钥和证书签署本地生成的未签名 APK。输入限可信的自有构建文件。JDK 11 以上可在仓库根目录测试。

```sh
out=$(mktemp -d)
javac --release 11 -encoding UTF-8 -d "$out" framework/src/iconkit/*.java framework/Check*.java
java -ea -cp "$out" Check
java -ea -cp "$out" CheckThemes
```

## Android 主题导出（实验）

ThemeArchive 在 Java 中写入静态图标主题，调用方提供 PNG 和预览渲染器。PackMapping.themeIcons 按包名合并，可限制可见入口。同一包的唯一手选会覆盖默认图。不同手选冲突或默认图不唯一且未手选时跳过。手机集成见 [pack/toast](https://github.com/Brhiza/iconkit/tree/pack/toast)。

| 输出 | 图标布局 | 格式参考 |
| --- | --- | --- |
| vivo ITZ | icons/包名.png | [OriginOS ITZ](https://github.com/NoelLuo/originos-itz-theme-studio) |
| 小米 MTZ | icons 内 res/drawable-xxhdpi | [IconPack to MTZ](https://github.com/Adiker/IconPack-to-MTZ) |
| 华为 HWT | icons 内包名 PNG，HwTheme | [华为主题规范](https://developer.huawei.com/consumer/cn/doc/themes-specification-0000001160896163) |
| 荣耀 HNT | icons 内包名 PNG，HnTheme | [荣耀主题工具](https://developer.honor.com/cn/kitdoc/content/11106/guides/themetool.md)、[图标结构](https://github.com/mocehu/themeshift/blob/main/docs/honor-icon-spec.md) |
| ColorOS THEME | themeInfo.xml，icons 内 allApps.xml 和 res/drawable-xxhdpi | [OPPO 规范](https://open.oppomobile.com/new/developmentDoc/info?id=12057)、[ColorOS 17 结构参考](https://github.com/YL1526/ColorOS17-Theme-Studio) |
| 通用 ZIP | 包名.png | 解压使用 |

在系统混搭时仅选择图标。调用方按 Format.canvas() 和 Format.inset() 渲染，ITZ 默认使用 320 像素画布，四周各留 34 像素透明边。ITZ_COMPAT 为 192 像素，无额外留边。ITZ 增加 [zTheme](https://github.com/St-Dct/zTheme) 使用的根目录 thumbnail.png。HNT 两层 ZIP 均写入 DOS 文件属性。

不含壁纸、系统覆盖层或动态资源，iQOO 11S（OriginOS 4、i主题 11.5.5.0）实测未收录本地 ITZ。桌面单独加载部分图标成功，不能据此推断整包可导入。其他厂商尚未真机验证。

## 电脑端 Python 导出（实验）

使用 Python 3.9 以上和 Pillow 9.1 以上。输入 APK 需包含 assets/appfilter.xml 和 res/drawable-nodpi-v4 下的方形 PNG。读取打包成品，无需签名密钥。以吐司为例，先在 pack/toast 构建调试包，再运行以下命令。

```sh
for fmt in itz mtz; do
  python3 framework/export_themes.py dist/toast-icon-pack-1.8.5-debug.apk "dist/toast-1.8.5.$fmt" --title 吐司拟物 --author Brhiza --version 1.8.5
done
```

- vivo / iQOO ITZ 使用 icons/包名.png，包含桌面预览与缩略图，默认输出 320 px 留边版，旧参数 `--vivo-style` 仍可用。加 `--vivo-compat` 输出 192 px 兼容版。默认省略 sysromver，可用 --rom 指定。结构参考 [OriginOS ITZ Theme Studio](https://github.com/NoelLuo/originos-itz-theme-studio)。
- 小米 MTZ 使用嵌套 icons 压缩包中的 res/drawable-xxhdpi/包名.png，默认 uiVersion 为 12，可用 --ui 调整。结构参考 [IconPack to MTZ](https://github.com/Adiker/IconPack-to-MTZ)。
- MTZ 保持 192 × 192。两种格式均使用 RGBA PNG，保留包名大小写。同包多图跳过，旁边生成 CSV。包含仅包名映射，导出数量不代表真实启动入口命中。无壁纸、锁屏或动态日期。重复运行需换新文件名。

[MIT](https://github.com/Brhiza/iconkit/blob/main/LICENSE) 仅适用于项目自有代码，图片、品牌和第三方材料不在授权范围内。
