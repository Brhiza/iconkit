# IconKit

Android 图标包框架，提供启动组件映射、个性版 APK 签名及静态主题导出。完整应用见 [吐司拟物](https://github.com/Brhiza/iconkit/tree/pack/toast)。

## Java

`PackMapping` 合并内置映射和手选结果。`ApkV2Signer` 使用调用方的密钥签署自有 APK。`ThemeArchive` 输出 ITZ、MTZ、HWT、HNT、ColorOS THEME 或 PNG ZIP。渲染时按 `Format.canvas()` 和 `Format.inset()` 取画布与留边。

在仓库根目录使用 JDK 11+ 运行测试。

```sh
out=$(mktemp -d)
javac --release 11 -encoding UTF-8 -d "$out" framework/src/iconkit/*.java framework/Check*.java
java -ea -cp "$out" Check
java -ea -cp "$out" CheckThemes
```

## 电脑端导出

使用 Python 3.9+ 和 Pillow 9.1+，从吐司格式的 APK 导出 ITZ 或 MTZ。

```sh
python3 framework/export_themes.py input.apk output.itz --title 吐司拟物 --author Brhiza --version 1.9.2
```

ITZ 默认 320 px，每边预留 34 px。加 `--vivo-compat` 导出 192 px。输出文件名改为 `output.mtz` 可导出小米主题。同一包名对应多张图时跳过并记录到 CSV。主题只包含静态图标，导入取决于系统和工具版本。
