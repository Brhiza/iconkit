# IconKit

Android 图标包框架，提供启动组件映射、个性版 APK 签名及静态主题导出。完整应用见 [吐司拟物](https://github.com/Brhiza/iconkit/tree/pack/toast)。

## Java

`PackMapping` 合并内置映射和手选结果。`ApkV2Signer` 使用调用方的密钥签署自有 APK。`ThemeArchive` 输出 ITZ、MTZ、HWT、HNT、ColorOS THEME 或 PNG ZIP。渲染时按 `Format.canvas()` 和 `Format.inset()` 取画布与留边。

## 统一构建

在 macOS 或 Linux 准备 JDK 17、Python 3.9+ 和支持 WebP 的 Pillow 11+。在 main 运行 `./build.sh check` 检查映射、主题和构建逻辑。打包另需 Android SDK 35、Build Tools 37.0.0 及调试密钥，可用 ANDROID_HOME 指定 SDK。

产品分支运行 `./build.sh debug`。构建共用 `dist/.images-cache.json` 复用内容未变的 WebP 与 PNG 判定结果（按包名隔离），并通过 `dist/.grade-cache.json` 对校色产物增量复用，仍对最终包逐张比对像素、抽样重算校色并验证签名、映射和自选包。删除缓存或运行 `./build.sh debug --no-cache` 可全量重做。`./build.sh release` 需要独立的本机正式签名，只生成本地产物。

渠道别名通过 `res/values/alias_icons.xml` 声明单跳资源引用，避免在主包与自选包重复存放相同图像。自选模板（`TPL1`）仅保留差异资源表、清单与 `classes.dex`，启动图标与 `res/xml/drawable.xml` 导出时直接复用主包字节以保持校色一致。

公共工具函数（TSV 读取、`appfilter.xml` 解析、SDK 定位、按需写盘与硬链接）收口在 `framework/common.py`，各产品来源完整性统一使用 `tools/check_pack_sources.py <style>` 核验（`check_sugar_sources.py` 为兼容转发入口）。

新增风格沿用产品分支的资源结构，在根目录 pack.json 配置风格键、更新服务标识和是否校色，例如 `{"style":"demo","updates":"toast-demo","grade":false}`。清单填写完整名称、版本和包名 com.alice.toast.demo，三个 provider 的前缀与包名一致。准备独立图稿与 design/demo-sources.tsv，正式构建要求覆盖完整。拟物保留历史包名和文件名。

公共修改从 main 合入各产品分支。在 main 运行 `python3 framework/audit.py 产品目录1 产品目录2` 检查代码一致性及身份冲突。在产品目录运行 `python3 tools/compare_packs.py 另一产品目录` 核对适配范围。

## 电脑端导出

使用 Python 3.9+ 和 Pillow 9.1+，从吐司格式的 APK 导出 ITZ 或 MTZ。

```sh
python3 framework/export_themes.py input.apk output.itz --title 吐司拟物 --author Brhiza --version 1.9.2
```

ITZ 默认 320 px，每边预留 34 px。加 `--vivo-compat` 导出 192 px。输出文件名改为 `output.mtz` 可导出小米主题。同一包名对应多张图时跳过并记录到 CSV。主题只包含静态图标，导入取决于系统和工具版本。

## 无损图标压缩

使用支持 WebP 的 Pillow 11+。运行 `python3 framework/icon_resources.py pack 校色后PNG目录 新的临时目录`，仅在体积更小且 RGBA 像素完全一致时使用 WebP。启动图 toast_self 保持 PNG。运行 `python3 framework/icon_resources.py verify 主包.apk 校色后PNG目录` 逐张检查最终资源。主题导出兼容两种格式，输出仍为 PNG。

## 厂商与原图核对

在产品目录运行 `python3 framework/oem.py --csv oem.csv`。按 `design/oem-packages.tsv` 中的厂商和完整包名核对入口，前缀候选仅供复查。构建时从渠道别名生成原版补充列表，系统应用原图的依据保存在 `design/smartisan-firmware.tsv`。

原版库可独立于原创目录扩充。`design/smartisan-library.tsv` 每行依次为包名、原图 ID、名称、分类、适配目标、资源地址或路径、元数据地址或类型、日期或机型、原图 SHA-256。目标为稳定 ID 时只替换该包下对应的用途，`*` 仅供尚无映射且在设备上只有一个可见入口的包使用，`=` 仅允许已核实的精确入口，`-` 保留为手选。发现不同应用共用包名且没有可信入口时，保留名称依据，将对应原图设为手选，避免自动误配。新入口落入已有 `*` 规则时需复核目标。`design/smartisan-roles.tsv` 记录通用用途的稳定 ID 和原图 ID。构建自动生成手选列表和优先规则。

历史名称和入口分开维护。`design/smartisan-labels.tsv` 依次为包名、核对状态、搜索别名和依据。状态 `record` 表示有目录记录，`visual` 表示按标识、包名或公开资料辨认，`pending` 表示旧名待核验，仅此类会尝试读取已安装应用的系统名称。`design/smartisan-components.tsv` 保存包名、完整启动类、来源，按补充库的默认原图生成精确入口。手选优先，关闭锤子优先时不加入补充入口。

入口来源用逗号分隔。`apk` 对应 `design/smartisan-apks.tsv` 的包名、启动类、类型、版本、历史地址、原始清单 SHA-256、整包 SHA-256 和签名证书 SHA-256。末两列为 `-` 表示仅核对了清单。其余新增来源在 `design/smartisan-tables.tsv` 按代号记录固定版本的 XML 地址和 SHA-256。历史记录不能保证当前版本仍使用该入口。
