# 迁移风险登记（MIGRATION RISKS）

- 基线：`main` @ `92b2353`（v1.3.1）；审计日期 2026-12-30
- 评分：严重度（高/中/低）× 发生可能性；「证据」列给出可核对的文件/行/实测结果。蓝图 Phase 1 开工前请先看完本表。

## 风险总表

| ID | 风险 | 严重度 | 证据 | 影响 | 缓解措施 | 需要决策？ |
|---|---|---|---|---|---|---|
| R-01 | **WebView 的 IndexedDB 不能被原生/Room 直接读**，数据只存在于 WebView 数据目录（源 `https://appassets.local`） | 高 | `MainActivity.shouldInterceptRequest` 提供 `appassets.local`；`store.js` 用 `indexedDB.open('wordpalace',1)` | 只要删除/替换 WebView 或清数据，所有卡片/图片/宫殿/统计不可恢复 | 保留旧 WebView 到迁移验收完；新加「全量导出」桥（见 R-02）把 JSON 交给 Kotlin 落盘后再转 Room；迁移前后各做一次自动备份 | 否（必须有） |
| R-02 | **现有 `exportAll()` 覆盖不全**：没有 `daily`、`meta.read/star/feeds/fulltext/tr`；`importAll` 忽略 `settings`；无事务/校验/回滚 | 高 | `store.js:443-481`；`DATA_SCHEMA.md §4` | 若直接拿旧导出 JSON 当迁移源：打卡/连续天数、收藏/已读、订阅列表、设置全部丢失；导入失败会留下半套数据 | 实现 `LegacyBackup` v2 导出器（IndexedDB 全 5 表 + localStorage settings），dry-run 摘要 + 事务 + 回滚 + 原数据不动；旧 JSON 仍可导入但标「本地备份，不含统计」 | 否（必须） |
| R-03 | 图片以 base64 dataURL 存 IndexedDB（1400px/JPEG84，单张约 150–400KB，转 JSON 再膨胀 ~33%） | 高 | `ImageUtil.MAX_EDGE=1400`、`QUALITY=84`；`store.js addImage.dataUrl` | 大备份/大迁移时内存峰值、超时、OOM；缓慢 | 迁移分批（如 20 张/批）并显示进度；新存储改用应用私有文件+哈希；逐张校验；保留旧数据 N 天 | 否 |
| R-04 | **SM-2 变体与统计口径易改偏**（`due=now+10min`、`grade3 ×1.3`、`ease` 下限 1.3、`reps 1→1d/2→6d`、本地时区 `dayKey`、忘记重排队尾、`daily.correct` 恒 0） | 高 | `store.js applyReview/streak/bumpDaily`；`view-review.js answer/buildQueue` | 任何偏差都会让老用户复习节奏变化；回归测试难发现 | 金样：50–100 组旧算法输入→期望输出（注入时钟）；复习队列、`daily`、`streak` 各自单测；不要顺手「修」`correct` 字段 | 需确认是否保持 bug-for-bug 兼容 |
| R-05 | **构建链迁移成本**：无 Gradle/AndroidX、minSdk 21、离线可复现、8.7MB → Kotlin+Compose+Gradle | 高 | `build.sh`；`AndroidManifest minSdk 21`；APK 实测 9,129,175 字节（其中原生库+模型 7.8MB 压缩） | Compose/AndroidX 引入 maven.google.com 依赖（首次构建要联网）；APK 体积预计明显上涨；离线可复现丧失；LiquidDock 需 minSdk 26、完整 AGSL 折射需 API 33+，Dynamic Color 需 Android 12+ | Phase 1 前决定 minSdk 与依赖基线（BOM 版本）；把 `prebuilt/` 来源与哈希固化；同一 CI 上同时跑旧 `build.sh` 回归 | **是**：minSdk 21→26？是否接受联网构建与体积增长？ |
| R-06 | 订阅预算紧耦合：JS `DIRECT 5500 / WEBVIEW 7000 / SOURCE 10000 / HARD 14000` ↔ `Net` 连接 2500+读 2000 ↔ 隐藏 WebView 看门狗 6000 | 中 | `feed.js:36-46,431,446-450`；`Net.java:86-87`；`Bridge.java:573` | 只改一边就会出现「JS 已判超时、原生还在跑」或「永远等不到错误」；测试断言已过时（见 R-10） | 超时配对写成一张常量表/配置；新实现用统一预算对象；单测覆盖边界 | 否 |
| R-07 | **`Net` 不适用于 AI 调用**：固定 2.5s 连接 + 2s 读超时、4MB 上限、无流式、不支持长响应 | 中 | `Net.java:19,86-87`；`Bridge.java http()` | 接 AI 一定会误超时/截断；硬塞进 `Bridge.http` 会拖垮订阅与查词 | P4 独立网络层（OkHttp/Ktor）+ OpenAI-compatible Provider；SSE/流式；429/超时重试与取消；Key 存 Keystore/EncryptedSharedPreferences 且默认不进备份导出；发送前展示给用户 | **是**：AI 优先级是否提前到 P2 前？ |
| R-08 | 第三方接口无 SLA：有道 suggest/jsonapi、gtx、MyMemory、dictionaryapi 随时限流/改版/被 WAF 拦 | 中 | `dict.js`、`translate.js`、`feed.js` 头注释；audit 只跑了打桩/离线测试，未跑真实网络 | 在线查词/翻译/部分订阅源可能直接失效 | 保持「离线优先 + 可配置备用源」；重制时把 Provider 化（含 AI）；错误原因区分并告知用户；界面不要强依赖在线 | 否 |
| R-09 | ROM/WebView 兼容陷阱：IndexedDB 打开挂起（7s 超时进内存模式）、`onblocked`、`prefers-color-scheme` 不跟系统、15 秒启动阈值 | 中 | `store.js` 注释（澎湃 OS/Android 17 实测）；`theme.js` 注释；`diag.js` | 迁移功能做成原生后同类问题会变少，但**旧 WebView 期**仍存在；用户设备上可能已处于内存模式（无持久数据，不用迁） | 新存储启动超时与只读降级策略照搬；诊断面板保留；迁移入口判断 `Store.storageState/memoryMode` 并提示 | 否 |
| R-10 | **测试资产不全**：`test/run.sh`、`server.py`、`cdp.js` 不在仓库；`test/site` 过时且缺资源；`feed budget` 断言过时；无 instrumentation/真机测试 | 中 | `BUILD_BASELINE.md §3-4` | 谁都无法一键回归；1 条断言失败会误导后续开发者；OCR/TTS/相机路径零自动化 | Phase 1 前修测试：改 7500→5500、重建 `test/run.sh` 等（或直接迁 Gradle 测试）；把本次临时 harness 作为参考 | 否 |
| R-11 | 许可合规缺口：APK 内无任何许可文本；tessdata_fast 未列入 NOTICE；Tesseract4Android「4.9.0」仅口头声明，未固化来源/哈希；LiquidDock 许可未明；duolingo-clone 素材与 Duolingo 商标不可用 | 中 | `LICENSING_REPORT.md` §1–§6；APK zip 列表 | 法律义务违反（MIT/Apache 要求随分发附带声明）；误用素材会有商标/版权风险 | 重制 APK 内置 `assets/licenses` + 「开源许可」页；固化 prebuilt 来源；LiquidDock/语音模型逐项核许可 | 否（必修） |
| R-12 | 安全面：`allowBackup="true"` 未配规则、`cleartextTrafficPermitted="true"` 全局、主页 JS 可访问全部 18 个桥方法、隐藏 WebView 开 JS + 混合内容、`index.html` 无 CSP | 中 | `AndroidManifest.xml:28,33`；`network_security_config.xml:14`；`MainActivity` 95；`Bridge.ensureFetchView` | 系统自动备份可能带走学习数据；明文流量可被中间人；未来若主页被注入即可调原生方法 | 迁移后：`dataExtractionRules` 排除/明确备份范围；明文仅按域名白名单（订阅源 http 域名）；CSP 只允许 `appassets.local`；新桥按能力拆分权限 | 否 |
| R-13 | 发版与覆盖安装：用户已确认**包名不改**（`com.wordpalace.app`）；「舍弃旧 Releases 重新发」的删除动作不可逆；若换成新签名会无法覆盖升级 | 中 | 用户 2026-12-30 指示；`version.json` versionCode=10；`AGENTS.md §10` 禁止未确认改 applicationId/签名/渠道 | 换签名→老用户必须导出备份再卸载；versionCode 不大于 10 → 系统拒绝升级；删 Release 后旧安装包不可再下载 | 若沿用发布 keystore（本地/CI 保管，不在仓库）→ versionCode 11 起；删除旧 Release 前先备份 APK 与 `v1.3.1` tag；审计 keystore（`wp-audit.jks`）**不可用于发布** | **是**：签名是否沿用、旧 Release 是否删除、是否从 1.0.0 重编版本号？ |
| R-14 | 「重新发版」若降级 versionName（如 2.0→1.0）但 versionCode 必须递增，展示会不一致；旧版本检查逻辑依赖 `version.json` | 低 | `app.js` 版本读取 `assets/www/version.json`；`build.sh` 会核对 | 用户看到 1.0.0 实际是 versionCode 11 | 定命名规则并写进版本脚本（如 versionName 2.0.0 / versionCode 11） | **是** |
| R-15 | 仓库卫生：`screenshots/` 20 个 PNG 文件名是 GBK→UTF-8 乱码；README 与快照不一致（缺测试脚本、下载表）；tags v1.2.2–v1.3.0 指向同一提交 | 低 | `os.listdir('screenshots')`；`git ls-tree`；`git ls-remote --tags` | 文档/归档可读性差，不影响运行 | 重制时截图改名（英文/拼音）；README 重写；不改旧 tag | 否 |
| R-16 | i18n 双轨：625 条英文文案 + 527 繁体整串 + JS 内大量 `T('中文')` 直接写死 | 低 | `i18n-data.js` 头部；`*.js` 中 `T('…')` | 新 Compose 文案若直接写中文会把英文/繁体界面做丢 | 新原生字符串资源（values-en / values-zh-rTW）走同一 i18n 源生成，或复用 `tools/i18n` 流程 | 否 |
| R-17 | 旧设备 WebView 版本：`reader.js:477` 使用 ES2018 后行断言 `(?<=…)`，需 Chromium ≥62；minSdk 21 的老 WebView 可能直接语法错误 | 低 | `reader.js:477`；README 已提示 WebView≥62 | Android 5.x 原生 WebView 老旧时阅读正文提取可能失败 | 迁移抬 minSdk 26 后基本消除；否则保留降级路径 | 与 R-05 一并决策 |
| R-18 | **范围风险**：蓝图 v0.2 没写用户大纲中的多邻国 UI、LiquidDock、打卡积分、日历提醒、桌面小组件、历史今天/每日知识/每日美句、语音转文字与发音评判、拼读写评、笔记 OCR 去噪/AI 规范总结、QQ/网盘备份 | 中 | 蓝图 PRD vs 用户大纲（见对话记录） | 按蓝图直走会漏需求；后期加小程序件要改原生层（AppWidget 无法用 WebView 做） | 把大纲并入蓝图 v0.3（见下节「建议新增 ADR」）再进 Phase 1 | **是**：AI 优先级、小组件/语音排期 |

## 建议新增 ADR（Phase 1 前）

1. **ADR-001 数据迁移**：LegacyBackup v2 字段清单 + 迁移是否包含订阅缓存/翻译缓存（建议不迁 `tr`/`fulltext`；`read`/`star` 迁；`feeds` 订阅列表从 `settings.feeds`/目录默认重建，缓存重抓）→ 需用户确认。
2. **ADR-002 构建与平台底线**：Gradle + Compose 版本、minSdk（21 还是 26）、是否允许联网构建、APK 体积上限、是否继续保留 `build.sh` 双轨。
3. **ADR-003 AI Provider 与隐私边界**：OpenAI-compatible 契约、流式、超时/重试、Key 存储与备份排除、发送前预览内容（OCR 原文/笔记节选）。
4. **ADR-004 新增模块底座**：通知（AlarmManager vs WorkManager vs 日历）、AppWidget 数据同步（JS→原生快照）、AFR/AGSL 降级（API 33+）、离线语音模型体积与下载策略。
5. **ADR-005 发版**：包名 `com.wordpalace.app` 不变；签名沿用与否；`versionName` 规则（是否 2.0.0）+ `versionCode` 11 起；旧 Releases 处置。

## 本阶段没有做的事（避免误解）

- 没有改任何旧代码/资源/测试（`git status` 仅新增 `docs/audit/`）。
- 没有在真机上跑过 OCR/TTS/相机/真实订阅源。
- 没有执行 `tools/fetch_deps.sh`（未验证从 jitpack 重新拉依赖可用性）。
- 没有跑 PowerShell 脚本（`verify_apk.ps1`、`xlsx_to_book.ps1`、`check_bridge.ps1` 等）。
- 没有安装/验证 `LiquidDock`、`duolingo-clone` 等重制参考项目（只在上一轮对话中核对了技术栈与许可证疑点）。