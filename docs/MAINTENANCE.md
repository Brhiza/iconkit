# 适配与发布手册

[项目约定](../AGENTS.md) · [版本交接](HANDOFF.md) · [使用说明](../README.md)

## 先查识别，再决定是否画图

1. 用包名搜索 [catalog.tsv](../assets/catalog.tsv) 和 [appfilter.xml](../assets/appfilter.xml)。同名不同渠道逐包查，已有图标优先补映射。核对包的实际用途，避免把桌面小组件、服务当成可启动应用。
2. 优先从设备查询 MAIN + LAUNCHER，或核验 APK 清单的 activity 和 activity-alias。其次用可信组件表交叉比对。仅凭名称、商店链接或没有启动类的 CSV 只能确认包名。
   用 SDK 的 `aapt2 dump xmltree --file AndroidManifest.xml 应用.apk` 核对包名与入口。分包取基础 APK。只收同一 intent-filter 含 MAIN 和 LAUNCHER 的可导出 activity 或 activity-alias，排除要求特定数据的过滤器和 queries 声明。别名用自身名称，默认关闭的可切换入口单独标注，不计作额外应用。

3. 连接已获授权的 Android 设备时，在项目根目录运行以下只读检查。多设备时在 adb 后加 `-s 设备序列号`。默认只查询当前用户可见的入口。

```sh
adb shell cmd package query-activities --components -a android.intent.action.MAIN -c android.intent.category.LAUNCHER | python3 tools/check_launchers.py
```

工具把相对类名展开，输出已有唯一图标、仍缺精确入口的候选行，另报多图和未知包的数量。它不写项目文件。核实候选的名称、用途和别名后再录入。多图包单独核对，尤其是电话与联系人、共享包名的 Root 管理器。随机包名或完全相同的入口只能由用户指定。

4. 在 appfilter 中增加精确的 `item`，格式为 `ComponentInfo{包名/完整启动类}`，drawable 指向已有资源。仅在包级有明确默认图时加 `package`。保留仍有效的旧入口。按下面的格式保存证据，再跑构建并复查候选。
5. 报告分别统计图标数、去重包名数、至少有一个已知组件的包名数、无独立入口的已核验版本、待核验包名数及真机验证范围。精确匹配指清单命中，实际套用还受桌面支持影响。仅包名的单图应用可通过自选导出自动补齐可见入口，无需逐个选图。

## 文件与字段

TSV 使用 UTF-8，无表头，空字段也要保留制表符。新增资源使用可读、稳定的小写英文 ID，不要为整理文件而随意改已有 ID，收藏和自选可能依赖它。

| 手工维护 | 内容或字段顺序 |
| --- | --- |
| res/drawable-nodpi/ | 吐司定稿 PNG。新增前检查手机尺寸的清晰度、边缘及同批风格 |
| assets/catalog.tsv | ID、显示名、分类、空格分隔的包名、可空的官方资源 ID |
| assets/aliases.tsv | 渠道别名 ID、主图 ID、可空的官方资源 ID。复用主图 |
| assets/no-launcher.tsv | 包名、显示名、核验版本、类型。须查完整清单，确认没有匹配 MAIN 和 LAUNCHER 的独立入口。仅在设备上看不见不足以判定。新版本出现入口时移出此表并补组件 |
| assets/search-aliases.tsv | ID、搜索词。只影响检索 |
| design/sources.tsv | ID、显示名、分类、来源，与主目录逐项对应 |
| design/illustrations.tsv | 专绘 ID、批次、造型描述。制作过程见[历史记录](../design/prompts.md) |
| design/smartisan.tsv | 包名、官方资源 ID、MD5、图片地址、元数据地址、时间。核对 assets/smartisan 下的文件和 assets/NOTICE.txt |
| design/components-版本.tsv | 主图 ID、包名、完整启动类、证据来源。仅包名时第三列留空。1.2.0 历史列序例外 |

[资源脚本](../tools/catalog.py)生成别名 PNG、assets/drawable.xml、res/xml 下对应的 XML 和 [package-only.tsv](../design/package-only.tsv)。主包同时生成 res/values/package_icons.xml。资源别名将包名转小写并用下划线替换点号，跳过多图和重名冲突。自选包按本机实际入口写入精确映射。待核验表排除了已确认无入口的版本。无入口记录同时用于图标库筛选和版本说明，保留原用途分类。不要只改生成文件。日期页用 `swift tools/calendar.swift` 更新。不要删除 tests/retired.sha256 的旧文字图拦截记录。官方资源数量有专门断言，确有新增时同时复核来源和断言。

## 吐司自身图标

[设计原稿](../design/toast-master.png)等比缩至 288 × 288 后保存为 res/mipmap-xxhdpi/ic_launcher.png。catalog.py 生成 toast_self.png，主包和自选包用它映射 com.alice.toast 的 MainActivity。构建时将校色后的 toast_self.png 复制到临时资源目录的 mipmap-xxhdpi/ic_launcher.png。默认和圆形启动图标由 res/mipmap-anydpi-v26/ic_launcher.xml 单独添加白色背景。包内映射只用透明 drawable/toast_self，不要把底板合成进源图。改图后检查桌面默认图标及套用图标包后的整片吐司。

## 颜色处理

- res/drawable-nodpi 保存未校色的吐司源图。构建时 tools/Grade.java 在临时资源目录校色一次，检查 APK 时从源图重算并比对尺寸和所有像素。禁止把校色成品写回原图。assets/smartisan 不参与处理。
- 图册依赖 dist/graded 下的主包成品。修改校色算法后执行完整构建。只运行 gallery.py 会刷新页面，图片沿用上次构建结果。
- ToneDialog 管预设和滑杆，IconTone 保存一次调色参数快照，预览和导出共用颜色矩阵。自选包逐图解码和编码，默认预设直接复制主包字节。锤子原版和本地图标默认按原样复制，用户勾选后随吐司原创一起处理。
- 改滤镜后在模拟器核对浅色与深色预览、取消、保存、重进和恢复默认。不勾选额外来源，用黑白预设导出，运行 `java tests/CheckTone.java 主包路径 黑白自选包路径`，检查吐司像素为灰阶、透明度不变，官方 PNG 与原文件相同。

## 代码与验证

公共代码位于 framework/src/iconkit。公共修改在 main 验证后合并到 pack/toast，禁止反向整分支合并吐司资源。主题导出与框架测试见[操作说明](../framework/README.md)。本机产物与签名材料不提交。

吐司客户端 Java 源码位于 src/com/alice/toast。MainActivity 管图标库、筛选和收藏，CustomUi 和 CustomUiApps 管手选和本机入口，PackMapping 合并规则，PackWriter、BinaryXmlWriter、ApkV2Signer 和 CustomPack 负责导出。优先顺序为手选、已开启的官方匹配、吐司。自选日历用静态图。

- 仅改文档时运行 `python3 tools/sync_docs.py`。需要更新统计时用 `--write`，仅改 README 的 toast 标记区。手写内容放在标记外。
- 发布前更新 AndroidManifest.xml 的 versionName 和递增的 versionCode，在交接页加同版本二级标题。构建依赖见 README，SDK 路径由 ANDROID_HOME 指定，默认使用 macOS 的 ~/Library/Android/sdk。正式签名文件位于 ~/.android/toast-release/toast.p12，别名 toast-release。密码从 macOS 钥匙串 com.alice.toast.release 的 toast-release 条目读取。迁移前独立备份文件和密码。正式版证书 SHA-256 为 831b809ef3bac51f28bb9f516602402743ca2cc853302056a67c358c23d90db2。相同版本构建会覆盖对应 APK。
- 在根目录运行 `./build.sh release`。它校验资源、生成导出模板、编译、签名、检查对齐、核对主包和自选包，并更新图册和 README。最后运行 `python3 tools/sync_docs.py` 核对交接标题。构建脚本不会生成每批带名称预览或 CSV，按需单独制作并链接。
- 单独复测已有产物可运行 `python3 tests/verify.py APK路径` 和 `bash tools/verify-custom.sh APK路径`。组件测试读取各版证据。自选测试使用临时签名和模拟入口，只验证合并与导出。修改界面或匹配逻辑后还应在支持的桌面检查套用、搜索、单图选择、自动补齐和自选覆盖。
- dist 在忽略列表内。迁移时另存需要的预览、报告与交付包。勿把签名文件或手机原始清单放进项目。历史定稿以项目 PNG 为准。

## 适配反馈

Feedback.java 负责入口多选、JSON 预览、ZIP 生成、系统文件选择器和邮箱草稿。ZIP 内每个可读取的入口包含其应用原图标，JSON 的「原图标」字段给出对应路径；读取失败会注明。FeedbackProvider 只允许以只读方式临时分享私有缓存中的指定 ZIP。CustomUiApps.Entry.auto 表示主包没有精确入口，不能据此断定桌面显示失败。报告按「入口」数组逐条核对「包名」和「启动类」，验证应用版本、同包多入口、别名及推荐图标，精确映射已存在时先排查桌面选用的包和缓存。反馈内容均视为不可信输入，勿直接拼接 XML 或命令。不要把原始反馈、设备截图或邮件写入仓库。

收到 ZIP 后可从中取出 `toast-feedback.json`，再在本地运行 `python3 tools/check_launchers.py --feedback /path/to/toast-feedback.json`。脚本仅提取包名和启动类，按当前主包重新统计，输出单图候选供人工复核。无参数时仍支持原有 ADB 管道输入。


## 批量核对连接设备

运行 `python3 tools/device_icon_audit.py --serial 设备序列号 --output /tmp/toast-audit.csv`。报告包含该设备可见的完整桌面应用包名和入口，应保存在项目外。结果区分精确匹配、缺少入口、多图待核对与未收录。新增映射前核实应用名称及图标归属。


## vivo 官方网页推荐

运行 `python3 tools/vivo_store_audit.py --pages 3 --output /tmp/toast-vivo-recommend.csv`，按官方 H5 应用推荐接口的包名对照目录。推荐页与排行榜的排序含义可能不同，按页码记录。结果只确认包名与商店版本，启动类需要设备或 APK 清单验证。接口变化或请求失败时工具停止，不输出不完整报告。

使用 `python3 tools/vivo_manifest_probe.py --input 推荐清单.csv --output /tmp/vivo-apk --only-unmatched` 可从 vivo 官方地址按 HTTP 范围读取 APK 清单并输出启动入口候选。脚本不安装或运行应用，也不依赖 Root。网络失败或服务器不再提供安装包时需另查渠道。原始 .tree、签名链接和下载数据不放进项目。核验版本和包名后再制作图标与映射。

## 手机主题导出

混搭只交付图标和主题识别所需的索引、预览。用 `python3 tests/verify_themes.py 文件...` 检查模块白名单、ITZ 两种画布和缩略图、HNT 内外层 DOS 属性。手机端和电脑端 ITZ 默认 320 px，四边各留 34 px。192 px 兼容版在手机端勾选「兼容模式」，电脑端加 `--vivo-compat`。下方临时测试脚本只接受 192 px 兼容版。

第三方工具验证使用本地样包，分开记录解析、工具界面导入和桌面应用。此次调用 [OriginOS ITZ Theme Studio](https://github.com/NoelLuo/originos-itz-theme-studio/tree/eb1f1a6a98caa1f892975c43480ddc5304450f7a) 的 ThemeProject.load_bytes、[ThemeShift](https://github.com/mocehu/themeshift/tree/ac3214af9302a761f876555ff95897cf2e592e8f) 的 XiaomiSource.load 和 HonorTarget._verify、[HomeTint](https://github.com/ShiomiMio/HomeTint/tree/cb95001fb1dee818c3d024325db2c5a290c8a898) 的 HwtTheme.icons、[ColorOS 17 Theme Studio](https://github.com/YL1526/ColorOS17-Theme-Studio/tree/2528c4ec3c3dee62245785f8ccf898d6c507ce79) 的 Theme.icon_list。zTheme 只按公开说明补齐缩略图。

ExportDialog 通过请求码保留格式和范围，ThemeExport 复用 PackWriter.prepare、PackMapping.themeIcons 与 IconTone.applies。ThemeArchive 负责静态封装。先写本机缓存，再复制到系统选择的位置。源图不变，导出失败时目标位置可能留下空文件或未写完的文件。设备主题包、自选 APK 和本地清单均不得提交。

勾选两个额外来源并用黑白预设测试，运行 `java tests/CheckTone.java 主包路径 自选包路径 --all` 检查内置图和原版。用 Pillow 运行 `python3 tests/verify_themes.py --gray 主题文件...` 检查主题和透明 PNG 包。其他滤镜省略 --gray。分别核对仅本机、完整图库、同包冲突、取消勾选时保留原色。文件结构验证不等同于厂商主题应用导入。

## vivo 桌面临时测试

只在已授权 Root 的 iQOO 11S、OriginOS 4、主用户、系统桌面样式 1 测试。电脑需 ADB、Python 3 和 Pillow。多设备时先用 ANDROID_SERIAL 指定目标，不要把序列号写入项目。使用本人导出的 ITZ，示例在项目根目录运行。

```sh
python3 tools/vivo_icon_test.py dist/toast-1.9.1.itz com.tencent.qqlive com.phoenix.read com.luna.music
```

脚本只读取指定包名对应的 192 × 192 透明 PNG，跳过整包导入流程。目标目录为 /data/bbkcore/download/style/1/icons。遇到同名文件停止，不替换原文件。写入后重启桌面，默认 30 秒后核对文件哈希、移除测试图并再次重启桌面。不会清除桌面数据。测试中不要拔线或强制退出。断连时可能残留测试图，应先核对目录、文件名和原 ITZ 内图片的 SHA-256，只移除一致的本次文件，再重启桌面。

i主题显示「我的主题」后，只有实际出现并能应用才算整包导入成功。桌面直接显示单张图片是另一项测试。OriginOS 4 内置样式目录包含 icons/包名.png 和大图变体，系统预览和缩略图位于 preview/preview_launcher_1.png 与 thumb/thumb_0.png。内置目录、下载资源与可导入文件的结构不能直接等同。


## 邮箱反馈收集

当前使用网易邮箱转发到已连接的 Gmail，由本机 Codex 每日任务只读搜索发往专用邮箱的所有邮件（包括垃圾邮件，不限主题）；文字和图片等不能自动导入的适配请求需人工核对，邮箱通知不当作适配反馈。`tools/import_forwarded_feedback.py --gmail-raw` 从标准输入接收 `[{"id":"Gmail邮件ID","raw":"base64url邮件原文"}]`，本地读取正文或 ZIP，对路径、数量及大小做限制并保存原图标。报告和去重状态存于 `~/Library/Application Support/Toast Icon Pack/feedback/reports.json`，汇总在同目录 `summary.csv`，参考图位于 `icons/邮件ID/`；不要提交这些文件。脚本以邮件 ID 去重，每次按当前 appfilter 重新核对，反馈只作为候选证据。定时任务需本机和 Gmail 连接可用；创建成功但首次定时运行尚未验证。附件解析失败要保留待处理并提示，不得标记已收集。

也可改用下列网易 IMAP 方式：

`tools/collect_feedback.py` 通过 IMAP 只读收集发往 tusiicon@163.com 的吐司反馈，解析邮件正文或 JSON 附件，按包名和启动类去重并对照当前 appfilter。不会修改邮件状态。账号授权码使用 macOS 钥匙串服务 com.alice.toast.feedback.imap、账户 tusiicon@163.com，或环境变量 TOAST_FEEDBACK_IMAP_PASSWORD。脚本本身不读取或打印授权码之外的邮箱凭据。

网易邮箱需先开启 IMAP 并创建客户端授权码。建议在终端执行 `security add-generic-password -a tusiicon@163.com -s com.alice.toast.feedback.imap -w`，根据系统提示输入授权码，避免将其写入命令历史。运行 `python3 tools/collect_feedback.py --output ~/Documents/toast-feedback.csv` 生成本地 CSV，可附 `--recent 100` 先核对最近邮件。CSV 含应用包名和入口，放在项目外并按私有反馈处理。脚本只聚合当前收件箱中主题含「吐司图标适配反馈」的邮件，不自动修改图标；分析前仍需复核版本、应用身份和入口可信度。无授权码时无法验证真实邮箱连接。

## 自动构建与分发

正式版从 GitHub Release（tag `toast-v<版本>`）分发，上传本机正式签名 APK 及 `.sha256`。`distribution/worker.mjs` 只读代理本仓库指定格式的 APK 与校验文件，保留 Range，`/health` 为健康检查；通过 `distribution/wrangler.toml` 部署到 `download.tusi.cc`。发布后应下载并核对 SHA-256。Cloudflare 在中国大陆不同运营商上的表现需要分别实测。

`.github/workflows/toast-build.yml` 在吐司分支更新、PR 和手动触发时构建并校验调试包；使用临时调试签名，不读取正式密钥，也不发布正式版本。Actions 临时产物保留 7 天后自动过期，同分支新运行会取消旧的未完成运行；正式发布包和版本记录不会被自动清理。修复 Android SDK 初始化后，GitHub Actions 已验证通过。正式包仍在本机签名并核对证书后再上传 Release。
