# 吐司图标包框架

Android 图标包框架，客户端界面基于 Kotlin + Jetpack Compose + [橘子 UI](https://github.com/Brhiza/orange-ui)（`orange-ui`），提供启动组件映射、个性版 APK 签名及静态主题导出。当前支持 12 套产品分支动态接入（由 `tusi-studio/studio/styles.json` 与各分支 `pack.json` 驱动），包括 [吐司拟物](https://github.com/Brhiza/tusi-icons/tree/pack/toast) · [吐司方糖](https://github.com/Brhiza/tusi-icons/tree/pack/sugar) · [吐司像素](https://github.com/Brhiza/tusi-icons/tree/pack/voxel) · [吐司轻拟物](https://github.com/Brhiza/tusi-icons/tree/pack/light) · [吐司玻璃](https://github.com/Brhiza/tusi-icons/tree/pack/glass) · [吐司方物](https://github.com/Brhiza/tusi-icons/tree/pack/fangwu) 等。

## Java

`PackMapping` 合并内置映射和手选结果。`ApkV2Signer` 使用调用方的密钥签署自有 APK。`ThemeArchive` 输出 ITZ、MTZ、HWT、HNT、ColorOS THEME 或 PNG ZIP。渲染时按 `Format.canvas()` 和 `Format.inset()` 取画布与留边。

## 统一构建

在 macOS 或 Linux 准备 JDK 17、Python 3.9+ 和支持 WebP 的 Pillow 11+。在 main 统一使用 `./tusi check`（等价 `./build.sh check`）检查映射、主题、新 ID 规范和构建逻辑。打包另需 Android SDK 36（compileSdk 36 / minSdk 26 / targetSdk 34）、Gradle 8.14.3（内置 wrapper）及调试密钥，可用 ANDROID_HOME 指定 SDK。

产品分支运行 `./build.sh debug`。构建通过固定 `.gradle-stage/` 增量同步与 `org.gradle.caching=true` 加速 Gradle 复用，共用 `dist/.images-cache.json` 按路径前缀与包名隔离复用主图、系列与原版 WebP/PNG 判定结果，并通过 `dist/.grade-cache.json`、`dist/.series-grade-cache.json` 与 `dist/.smartisan-norm-cache.json` 对校色和原版归一化产物增量复用，仍对最终包核验图像尺寸与画质、抽样重算校色与归一化并验证签名、映射和自选包。厂商主题限制、系统别名与兜底规则统一收口在 `design/theme-vendors.json`。删除缓存或运行 `./build.sh debug --no-cache` 可全量重做。`./build.sh release` 需要独立的本机正式签名，只生成本地产物。

渠道别名通过 `res/values/alias_icons.xml` 声明单跳资源引用，避免在主包与自选包重复存放相同图像。自选模板（`TPL1`）仅保留差异资源表、清单与 `classes.dex`，启动图标与 `res/xml/drawable.xml` 导出时直接复用主包字节以保持校色一致。

公共工具函数（TSV 读取、`appfilter.xml` 解析、SDK 定位、按需写盘与硬链接）收口在 `framework/common.py`，各产品来源完整性统一使用 `tools/check_pack_sources.py <style>` 核验。日常调度入口收口在 `./tusi`（`status` / `check` / `audit` / `sync` / `verify` / `build` / `bump` / `clean` / `new-pack` / `adapt`），所有测试统一放在 `tests/`，适配证据统一收口到 `design/evidence/`（`components-historical.tsv`、`components-oem.tsv`、`components-feedback.tsv`、`manifests.tsv`、`vivo-review.tsv`）。新图标 ID 须为 `app_<slug>` 或 `generic_<slug>`（小写字母、数字与下划线，历史 ID 保持不变）。

新增风格直接运行 `./tusi new-pack <风格键> --name <吐司名称>`（可加 `--grade`、`--smartisan`、`--register-studio`、`--dry-run`），自动从 `main` 创建稀疏产品分支与 worktree，无需再整份复制占位图或拟物历史表。公共适配数据（`assets/catalog.tsv`、`assets/appfilter.xml`、`assets/aliases.tsv`、`assets/launcher-labels.tsv`、`assets/no-launcher.tsv`、`assets/search-aliases.tsv`、`assets/series-icons.tsv`、`design/oem-packages.tsv`、`design/evidence/*.tsv`）统一在 `main` 维护一份，衍生 XML 与 `toast_self` 自身包名在构建时通过 `framework/pack_data.py` 动态生成，不提交进分支。根目录 `pack.json` 配置风格键、更新服务标识、是否校色和可选字段 `smartisan`（默认仅 `toast`、`light` 为 `true`，其余风格为 `false` 且自动剥离 `assets/smartisan/`、`official-*.tsv`、相关界面与原图列）、`release_mode`（`full` 或 `on_demand`，缺省为 `full`，`new-pack` 默认写入 `on_demand`）。共享常用应用分级表为 `design/core-apps.tsv`（T1 160 + T2 140 = 300 枚）。`on_demand`（邮件按需适配模式）正式构建要求全部现存 PNG 均通过来源核验且全部 **T1** 常用图标定稿就绪，其余应用按用户邮件反馈持续增补；`full` 模式与 `toast` 主包仍强制全目录定稿。拟物保留历史包名和文件名。

公共修改通过 `./tusi sync [all|release|developing|<风格键>]` 从 `main` 合入各产品分支，运行 `./tusi audit` 检查全部产品代码一致性及身份冲突。在产品目录运行 `python3 tools/compare_packs.py 另一产品目录` 核对适配范围。

## 电脑端导出

使用 Python 3.9+ 和 Pillow 9.1+，从吐司格式的 APK 导出 ITZ、MTZ、HWT、HNT 或 ColorOS THEME 轻量完整主题壳。

```sh
python3 framework/export_themes.py input.apk output.hwt --title 吐司拟物 --author Brhiza --version 1.9.8
```

产物均写入完整 Local File Header（无 Data Descriptor）、DOS 属性与显式空目录项，并自动去重大小写冲突包名、读取 `assets/aliases.tsv` 归并渠道别名、按厂商上限控容（HNT ≤96 MiB、HWT ≤192 MiB、ITZ ≤2000 图 / ≤240 MiB、MTZ/THEME ≤240 MiB）。HWT、HNT、ITZ、MTZ 与 Magisk 额外按完整 Activity 类名救回同包多图应用（跨包共享 Activity 时仍保留各自包级兜底，拨号包优先电话图标）；四类厂商格式均自动补齐官方历史系统别名，按需包缺失厂商独立 ID 时自动用通用系统图标兜底（绝不覆盖已有专属图或用户手选），MTZ 与非 vivo Magisk 额外补齐桌面一键锁屏开关（`status_bar_toggle_lock`、`status_bar_toggle_lock_on`）。ColorOS 使用 `oppo_default_wallpaper.jpg`/`oppo_default_keyguard_wallpaper.jpg`、`<packageInfo>` 仅声明真实存在的 `icons` 与 `wallpaper` 模块，`allApps.xml` 对同图标 key 共享去重引用同一份 PNG 以缩减包体，救回常用系统多图包，并支持 `--color-editor` 指定 `EditorVersion`（默认 `16000`，手机端自动读取 `ro.oplus.theme.version`）；MTZ 与 Magisk（非 vivo 320 px 模式下）输出 256 px、内嵌含异形缩放（`PointsMapping` 与 `54dp` 约束）的 `transform_config.xml` 并自动补齐 HyperOS 25 组历史系统别名（含 `com.android.phone`、`com.android.providers.contacts`、`CallLogProvider`、`com.miui.browser` 等），MTZ 额外写入最小空 ZIP `com.miui.home` 占位及 `en_US_*` 预览图；HWT/HNT 默认导出纯 ASCII 下划线文件名（防商店按时间戳重复新建），采用 2160×2160 方形主壁纸并补齐折叠屏/平板横屏与组件预览图（含 `com.hihonor.hncloud` 荣耀云空间），HNT 省略 `<screen>` 标签以兼容双屏；ITZ 默认 320 px（每边留 34 px），写入对齐 OriginOS 的 `launcher/iconsize.xml` 与 `launcher/xxxhdpi/iconsize.xml`（含可变圆角参数与 `<originostheme>1</originostheme>`），加 `--vivo-compat` 导出 192 px；可用 `--max-icons` 指定更小的图标数量上限。导出后导入系统并在「混搭」中只选「图标」。第三方主题包可能触发各厂商系统校验、试用限制或拦截，属系统限制，请自行搜索对应机型的导入教程。

可用独立体检工具对导出包执行跨厂商合规检查（对标 HomeTint、VFont、originos-itz-theme-studio、android-theme-tool、miui-perfect-icons）：

```sh
python3 tools/audit_themes.py output.hwt output.itz output.mtz output.theme [--color-editor 16000] [--strict] [--json]
```

输出文件名以 `magisk.zip` 结尾（或加 `--magisk`）可导出 Magisk / KernelSU / APatch 通用模块（自动识别 MIUI / HyperOS 与 OriginOS，安全清理小米应用商店云图标缓存而不锁目录）；加 `--vivo-style` 输出 320 px 留边版本。

### 可选动态图标支持（`--dynamic-icons`）

在产品导出弹窗或电脑端命令行加 `--dynamic-icons` 开启。底层采用单源素材协议（全部可选，缺哪组自动跳过，绝不写出空目录或损坏引用）：

- **动态日历（双模式）**：若包内已含完整 `calendar_d1..31`（如拟物 / 方糖 / 像素），小米 MTZ/Magisk 写入 `fancy_icons/com.android.calendar/calendar_d_1..31.png`、华为 HWT/荣耀 HNT 写入 `dynamic_icons/com.android.calendar/calendar1..31.png`（互斥省略背景底图与 launcher `theme.xml` 防撞字）、vivo ITZ 写入 `icons/dynamic_icon/com.bbk.calendar/1..31.png` + `manifest.xml`（`<dateimage>true</dateimage>`）、ColorOS 写入 `fancy_icons/ic_launcher_calendar/`；若无完整 31 天成品，放入 `assets/dynamic/calendar_bg.png`（及可选 `calendar_bg_dark.png`、`calendar_digit_0..9.png`、`meta.json`）后支持全厂商底图模式，包括 vivo ITZ 的 `calendar_bg.png` + `{,dark/}calendar_bg_1x1_{0,1}.png` + `manifest.xml`（十进制 RGB 色值）与 HWT/HNT 配套桌面模块 `theme.xml`。
- **动态时钟**：`assets/dynamic/clock_dial.png`、`clock_hour.png`、`clock_minute.png`（及可选 `clock_bg.png`、`clock_second.png`）→ 支持 MTZ/Magisk、HWT/HNT、ColorOS、vivo ITZ（`icons/dynamic_icon/com.android.BBKClock/`，自动将 12 点钟指针素材旋转 180° 对齐 OriginOS 6 点钟方向基准）。
- **动态天气**：`assets/dynamic/weather_bg.png`、`weather_sunny.png`（及可选 10 态天气图：`cloudy`、`overcast`、`fog`、`rain`、`heavy_rain`、`thunder`、`snow`、`night_clear`、`night_cloudy`）→ 支持 MTZ/Magisk（`fancy_icons/com.miui.weather2/` + `content://weather/actualWeatherData/1`）、HWT/HNT（`dynamic_icons/*.android.totemweather/`）与 vivo ITZ（`icons/dynamic_icon/com.vivo.weather/dynamic_weather_*.png`）。
- **配色元数据与定制数字字体**：`assets/dynamic/meta.json` 可选配置 `calendarDateColor`、`calendarWeekdayColor`、`calendarShadowColor`、`weatherTextColor`，以及排版与悬浮温度胶囊字段（`calendarUseBg`、`calendarDateX/Y/Size/Rotate`、`calendarDateStrokeColor/Width`、`calendarDateShadowColor/Dy`、`calendarAntiAlias`、`weatherTextSize`、`weatherPillY/Fill/Border/BorderWidth/Radius`）。放入精简数字子集字体 `assets/dynamic/digits.ttf`（仅含 `0123456789°-+ `，2–10 KB）后，导出全 6 格式时自动用 `calendar_bg.png + digits.ttf` 实时合成 31 张风格定制日历精灵图（`calendarUseBg: true` 可覆盖旧版 31 天图，华为/荣耀免生成 launcher 模块、vivo 输出 `<dateimage>true</dateimage>`），MIUI/Magisk 天气同时写入 `digits.ttf`、`fontPath="digits.ttf"` 与 `<Rectangle>` 温度胶囊。

`framework/build.py` 在检测到产品根目录存在 `assets/dynamic/` 时，除无损打入 APK `assets/dynamic/` 外，还会自动生成一加 / ColorOS 桌面原生动态图标所需的 `res/raw/{calendar,clock,weather}.xml` 并将图层写入 `res/drawable-xxhdpi/ic_dynamic_*.png`（不污染 `res/drawable-nodpi/`，不存在时零影响）。`tools/audit_themes.py` 同步校验 `UseDynamicIcon` 一致性、`manifest.xml` 合法性、禁止空动态目录、动态 PNG 尺寸与 HWT/HNT 桌面模块。

## 清理构建产物

在产品分支运行 `python3 tools/clean_dist.py` 预览待删的旧版 APK、临时实验目录与日志；确认后加 `--apply` 执行清理（保留当前版本正式/调试 APK、`.sha256`、`graded/`、`series-graded/`、图册与缓存索引）。

## 图标 WebP 压缩

使用支持 WebP 的 Pillow 11+。运行 `python3 framework/icon_resources.py pack 校色后PNG目录 新的临时目录`，保留原始分辨率，仅在体积更小且透明通道与可见画质通过阈值校验时使用高质 WebP（默认 `q=92`，可在 `pack.json` 的 `webp_quality` 覆盖）。主图、系列图标与原版补充图统一走按需 WebP 压缩，启动图 `toast_self` 保持 PNG。运行 `python3 framework/icon_resources.py verify 主包.apk 校色后PNG目录` 逐张检查最终资源。主题导出兼容两种格式，输出仍为 PNG。

## 厂商与原图核对

在产品目录运行 `python3 framework/oem.py --csv oem.csv`。按 `design/oem-packages.tsv` 中的厂商和完整包名核对入口，前缀候选仅供复查。构建时从渠道别名生成原版补充列表，系统应用原图的依据保存在 `design/smartisan-firmware.tsv`。

原版库可独立于原创目录扩充。`design/smartisan-library.tsv` 每行依次为包名、原图 ID、名称、分类、适配目标、资源地址或路径、元数据地址或类型、日期或机型、原图 SHA-256。目标为稳定 ID 时只替换该包下对应的用途，`*` 仅供尚无映射且在设备上只有一个可见入口的包使用，`=` 仅允许已核实的精确入口，`-` 保留为手选。发现不同应用共用包名且没有可信入口时，保留名称依据，将对应原图设为手选，避免自动误配。新入口落入已有 `*` 规则时需复核目标。`design/smartisan-roles.tsv` 记录通用用途的稳定 ID 和原图 ID。构建自动生成手选列表和优先规则。

历史名称和入口分开维护。`design/smartisan-labels.tsv` 依次为包名、核对状态、搜索别名和依据。状态 `record` 表示有目录记录，`visual` 表示按标识、包名或公开资料辨认，`pending` 表示旧名待核验，仅此类会尝试读取已安装应用的系统名称。`design/smartisan-components.tsv` 保存包名、完整启动类、来源，按补充库的默认原图生成精确入口。手选优先，关闭锤子优先时不加入补充入口。

入口来源用逗号分隔。`apk` 对应 `design/smartisan-apks.tsv` 的包名、启动类、类型、版本、历史地址、原始清单 SHA-256、整包 SHA-256 和签名证书 SHA-256。末两列为 `-` 表示仅核对了清单。其余新增来源在 `design/smartisan-tables.tsv` 按代号记录固定版本的 XML 地址和 SHA-256。历史记录不能保证当前版本仍使用该入口。
