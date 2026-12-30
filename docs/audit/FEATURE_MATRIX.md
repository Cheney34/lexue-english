# 功能矩阵（FEATURE MATRIX）

- 基线：`main` @ `92b2353`（v1.3.1）
- 说明：「现有验证」中 `功能测试` = `test/test-runner.js`（108 条断言，打桩模式 107 通过 / 1 条断言过时，详见 `BUILD_BASELINE.md`）；`桥接契约` = `test/site/bridge-contract-test.js`（9/9）；`jjs:` = `tools/test-*.js`；`自检` = `build.sh` 内建校验。
- 「迁移波次」沿用蓝图 Phase 5 顺序建议：设置 → 词典 → 复习 → 宫殿 → OCR → 阅读；Wave 0 = Phase 1–2 就要原生化；「保留 Legacy」= 可一直留在 WebView 直到等价替代。

## A. 学习域（背单词 / 记忆宫殿 / OCR）

| ID | 功能 | 入口 / 实现 | 关键数据 | 现有验证 | 迁移波次 | 风险/备注 |
|---|---|---|---|---|---|---|
| A1 | 5 个底部标签：图库 / 识图 / **背单词(首页)** / 阅读 / 词书；顶栏全局查词 + 设置 | `app.js` `TABS`、`index.html` | 无 | 功能测试 | 保留 Legacy（P1 壳 + 旧 WebView 路由） | 布局含 WebView 专用的返回栈 `App.push/pop` |
| A2 | 离线词典：26,202 词，列式 `words.json`（v/w/p/t/g/r），前缀/精确/变形（lemma）查询，词频 `count`，考纲标签 | `dict.js` `load/lookup/lemma/search`，`words.json` | 只读 assets | jjs: test-dict-books；功能测试 | P5-2 | 词条字段名/排序行为要与原实现逐项对齐（金样） |
| A3 | 10 本内置词书（core/zk/gk/cet4/cet6/ky/ielts/toefl/gre/oxford）+ 标签筛选 | `dict.js` `getBooks/bookEntries`，`books.json`（v1, books） | 只读 | jjs + 功能测试 | P5-2 | 书内词序 = 词频顺序，不可重排 |
| A4 | 用户导入自定义词书（xlsx→JSON→`meta.cbooks`，`[ [word, phonetic, trans] ]`） | `view-dict.js` 导入流程、`dict.js setCustomBooks`、`tools/xlsx_to_book.ps1` | `meta.cbooks` | jjs: test-dict-books（25 项） | P5-2 | 自定义词条进 `extra` 表，查词/复习/阅读都要能命中 |
| A5 | 在线查词补全（有道 suggest → jsonapi → MyMemory → dictionaryapi；失败 5 分钟缓存/成功永久缓存；原生通道不通走 WebView） | `dict.js online()` | `dict.js onlineCache`（仅内存，不持久） | jjs: test-dict-online（34 项） | P5-2（或 P4 Provider 化） | 第三方接口无 SLA；失败原因三类需保留 |
| A6 | 单词卡增删改：`upsertCard`、`deleteCard`、`cardMap` 内存索引 | `store.js`、`view-dict.js`、`ui-kit.js` | `cards` | 功能测试 | P2/P3（迁移核心表） | `id = word.toLowerCase()`，upsert 时字段合并规则要等价 |
| A7 | SM-2 变体复习算法（4 档：忘记/模糊/记得/简单 → q=2/3/4/5；忘记→reps=0/interval=0/learning/+10min；reps 1→1d、2→6d、>2→round(interval*ease)；简单再×1.3；ease 下限 1.3） | `store.js applyReview` | `cards` | 功能测试（间接） | P2/P3 | **算法必须按公式 1:1 复刻**，需金样例测试（见 MIGRATION_RISKS R5） |
| A8 | 复习队列构建：到期卡（`due<=now`）+ `newCards(min(dailyNew,30))`；到期<12 张才补新词；总量 `dailyLimit`（默认 120） | `view-review.js buildQueue`、`store.dueCards/newCards` | `cards`、settings | 功能测试部分 | P3 | 排序与截断规则是隐式契约 |
| A9 | 新词学习入口：按当前词书从未建卡词里取 `dailyNew`（默认 20）建卡并开会话 | `view-review.js startNew` | `cards`、`books` | 功能测试部分 | P3 | |
| A10 | 复习会话 UI：翻面、4 档打分、忘记→重排队尾当轮再考、自动发音、震动、进度、「完成」按钮、统计（`reviewed/learned/correct`） | `view-review.js renderSession/answer` | `daily` | 功能测试 | P3 | 每日统计口径（`bumpDaily`）需与旧版一致 |
| A11 | 连续打卡 streak（今天没复习不清零，从昨天倒推）与近 7 天统计 | `store.js streak/recentDaily/cardStats`、`view-review.js` | `daily` | 功能测试 | P3 | **每日打卡是用户大纲要扩展的基础** |
| A12 | 记忆宫殿 CRUD：宫殿/地点桩（图片桩）、地点排序（上移/下移）、备注、删除 | `view-gallery.js`（palace 分段）、`store.js addPalace/putPalace` | `palaces` | 功能测试 | P5-4 | loci 结构 `{id,title,imageId,words[],note}` |
| A13 | 地点桩挂词/解绑、地点内识图 OCR 挂词、加词后自动建卡 | `view-gallery.js`（openLocus）、`ui-kit.js` | `palaces`、`images`、`cards` | 功能测试部分 | P5-4 | |
| A14 | 图库：图片列表/相册导入/拍照/编辑标题标签备注/删除/从地点桩选图 | `view-gallery.js`、`store.js addImage`、`Bridge.pickImages` | `images`、`ImageUtil` | 功能测试 | P5-4 | 图片以 dataURL 入库（压缩至 1400px、JPEG 84）→ 迁移到文件/Blob 是重点风险 |
| A15 | 识图 OCR：拍照/相册取图 → Tesseract 识别 → 文本 → 拆词 → 加入复习/单词卡 | `view-scan.js`、`Ocr.java`、`Bridge.ocr` | `images.ocrText`、`cards` | 功能测试（mock） | P5-5 | 本机无真机，OCR 真实精度未验证；仅 `eng.traineddata`（英文） |
| A16 | 词卡详情面板（释义/音标/标签/加入复习/挂到图片或地点/跳转词典） | `ui-kit.js wordSheet` | `cards` | 功能测试部分 | P3/P5-4 | 跨模块聚合点，接口要优先设计 |
| A17 | 词典页：词书列表/词书详情/单词列表/搜索/标签筛选/「开始学习」 | `view-dict.js` | `words/books`、settings.bookId | 功能测试 | P5-2 | |

## B. 阅读域（分级短文 / RSS 订阅 / 正文阅读 / 翻译 / 朗读）

| ID | 功能 | 入口 / 实现 | 关键数据 | 现有验证 | 迁移波次 | 风险/备注 |
|---|---|---|---|---|---|---|
| B1 | 推荐短文：15 篇原创分级（level 1–3 ×5，10+ 主题），全文精读 + 生词统计 + 点词查询 | `view-read.js renderRec`、`articles.json` | 只读 assets | 功能测试 | P5-6 | 蓝图「每日知识/双语阅读」可复用该数据结构 |
| B2 | 订阅导航：推荐 / 订阅 / 收藏 三个分段 | `view-read.js render` | — | 功能测试 | P5-6 | |
| B3 | RSS/Atom/RDF 解析 + 非规范 XML 容错（strict 失败后清洗重试） | `feed.js parseFeed/sniffFormat` | — | 功能测试（FEED_CASES）+ jjs 无关 | P5-6 | 解析器行为较细，需保留金样例 |
| B4 | 双通道抓取：原生 `http` 直连（预算 5.5s）→ 被拦/失败切隐藏 WebView 的 `webFetch`（预算 7s）；单源 10s，硬闸 14s | `feed.js fetchFeed/withBudget`、`Bridge.http/webFetch` | — | 功能测试（mock）+ `Feed.budget` 断言 **已过时（期望 direct=7500，实际 5500）** | P5-6 | 预算与 Net.java 超时配对关系写死在注释里，迁移时勿改单边 |
| B5 | 订阅目录（49 源 / 7 类，39 个中文源）+ 默认启用 4 个（bne/xinhua-en/ecns/hn-best）+ 用户订阅增删/开关 | `feed.js catalog/add/remove/setOn/syncWithCatalog`、`feeds.json` | `meta.feeds.sources` | 功能测试 | P5-6 | |
| B6 | 自动/手动刷新：12h 过期、每源最多 40 条、并发抓取、进度、每源结果/失联标记、`lastResult` 原因 | `feed.js refreshAll/ensureFeeds/stats` | `meta.feeds` | 功能测试 | P5-6 | |
| B7 | 订阅源自动发现（粘贴任意网址找 feed）、OPML 导入/导出 | `feed.js discover/parseOpml/buildOpml/importOpml`、`Bridge.pickTextFile/saveFile` | 文件（≤4MB） | 功能测试 + 桥接契约 | P5-6 | 原生文件读写走 SAF |
| B8 | 已读/收藏标记、全部已读、屏蔽词过滤、删除订阅同时清缓存 | `feed.js markRead/toggleStar/blockedWords`、`view-read.js` | `meta.read.ids`、`meta.star.ids`、settings.blocked | 功能测试 | P5-6 | `id = hash(link||title)`（hash 算法需固化） |
| B9 | 正文阅读模式：抓原网页 → 正文抽取（article/main/密度启发式）→ 排版块（h/p/list/quote/img/code/table）→ 阅读设置（字号/高亮）→ 首次全量缓存 | `reader.js extract/fetchArticle/open/blocksHtml`、`view-read.js` | `meta.fulltext`（有容量上限） | 功能测试（SITE_HTML/NAV_HTML + fulltext 缓存断言） | P5-6 | 抽取规则长（817 行），**等价重写成本高 → 建议最后迁** |
| B10 | 中英对照翻译：按句切块 → `gtx` 失败回退 MyMemory/额度检测/回显判定 → 段落级缓存 → 注入译文节点/重试/清除 | `translate.js toZh/bilingual/retry/clear`、`Tr` 全局 | `meta.tr`（内存+持久缓存，上限未知） | jjs: test-translate（24 项） | P5-6 | 网络接口可能随时挂；重制时应可配置/可替换 |
| B11 | TTS 朗读：语速、自动发音、`auto`（优先英文）/`system` 模式、系统 TTS 设置跳转、`ttsInfo` 状态 | `Tts.java`、`Bridge.speak/stopSpeak/ttsInfo/setTtsMode/openTtsSettings`、`ui-kit.js` | settings.ttsRate/ttsMode/autoSpeak | 功能测试（mock 调用记录） | P3 或保留 Legacy | 真实发音依赖系统 TTS 引擎 |
| B12 | 阅读生词：正文中点词 → 词卡面板；`newWordsOf` 统计未入卡词 | `reader.js newWordsOf`、`ui-kit.js` | `cards` | 功能测试 | P5-6 | |

## C. 设置 / 数据 / 平台能力

| ID | 功能 | 入口 / 实现 | 关键数据 | 现有验证 | 迁移波次 | 风险/备注 |
|---|---|---|---|---|---|---|
| C1 | 设置项：每日新词/上限、自动发音、语速、TTS 模式、在线词典开关、自动更新订阅、订阅管理、屏蔽词、界面语言、主题、阅读字号/高亮、默认标签 | `view-dict.js` 设置分段、`store.js DEFAULT_SETTINGS` | `localStorage['wp.settings']` | 功能测试 | Wave 0（P1-P2） | **localStorage 不在 IndexedDB 导出源里**，迁移必须单独读 |
| C2 | 主题：跟随系统/浅色/深色（`data-theme` + CSS 变量；`isSystemDark` 原生兜底解决部分 ROM `prefers-color-scheme` 不跟随系统的问题） | `theme.js`、`index.html` 内联脚本 | `wp.settings.theme` | 功能测试部分 | P1 | 现有**没有**强调色/字号设置；新设计系统要覆盖旧 CSS 变量 |
| C3 | 多语言：中文/English/繁體，625 条英文 + 527 条繁体整串 + 3837 词组/1465 字映射（OpenCC 生成） | `i18n.js`、`i18n-data.js`、`tools/i18n_*` | 只读 assets | 功能测试 | P1 | 新原生字符串资源要建等价 i18n 管道 |
| C4 | 数据备份：`exportAll()` → JSON（v:1, exportedAt, settings, cards, images, palaces, books）通过 `<a download>` / 剪贴板导出 | `store.js exportAll`、`view-dict.js doExport` | 全量 | 功能测试部分 | P2（迁移工具基础） | **不包含**：`daily`、`meta.feeds/read/star/fulltext/tr`；`importAll` **只写 cards/images/palaces/cbooks，恢复 settings 被忽略**（见 MIGRATION_RISKS R3） |
| C5 | 数据恢复：`importAll(json)`（直接 `put`，无事务/校验/回滚/版本检查） | `store.js importAll`、`view-dict.js doImport` | 同上 | 功能测试部分 | P2 | 蓝图要求 dry-run + 事务 + 回滚 → 新迁移器不能照搬 |
| C6 | 诊断面板：存储健康度、内存模式、WebView/引擎信息、复制现场 | `diag.js`、`Bridge.platform` | `idbState` | 功能测试部分 | 保留 Legacy | 排查 ROM 兼容问题（IndexedDB 挂起/存储卡死）的救命入口 |
| C7 | 版本与更新日志：`version.json`（version/versionCode/buildDate/changelog） | `app.js loadVersion/changelogSheet` | assets `version.json` | 功能测试 | P1 | 版本号与 APK manifest 严格一致 |
| C8 | 原生桥（18 个 `@JavascriptInterface` 方法，17 处 JS 调用） | `Bridge.java`、`bridge.js`、`tools/check_bridge.py` | — | `check_bridge.py` 自检通过；桥接契约 9/9 | Wave 0 接口冻结 | 详见 `BRIDGE_INVENTORY.md` |
| C9 | 拍照/相册、文件选择、保存文件、外链打开、剪贴板、震动、Toast、退出 | `Bridge.java`、`CaptureProvider.java` | — | 桥接契约 / 功能测试 | Wave 0 | 零危险权限（无 CAMERA/存储权限；相机用 TakePicture 无需权限） |
| C10 | 构建系统：`build.sh`（7 步）+ `build.ps1` + 工具脚本（词库/i18n/图标/版本/校验） | `build.sh`、`tools/*` | — | 自检；见 `BUILD_BASELINE.md` | P0 已复现 | 无 Gradle/AndroidX；JDK 8+；aapt2/d8 34.0.0 |
| C11 | 离线可复现：仓库内含 `prebuilt/` 8 个 `.so`（两 ABI）、`eng.traineddata`、`words.json` 等 | `prebuilt/`、`app/assets/` | — | 构建实测 | P1 迁移时评估 | 切 Gradle 后依赖改从 maven 拉取，离线性丧失 |
| C12 | 测试资产：`test/test-runner.js`（108 断言）、`test/site/bridge-contract*`、3 个 jjs 测试、`check_bridge.py` | `test/`、`tools/` | — | 见 BUILD_BASELINE | P0/P1 回归基线 | **`test/run.sh`、`server.py`、`cdp.js` 不在仓库**；`test/site` 过时 |

## D. 现有功能没有、用户大纲要求新增（蓝图 v0.2 只部分覆盖）

| 大纲项 | 现状 | 建议归属阶段 |
|---|---|---|
| 多邻国风格学习路径（关卡/路径感/庆祝反馈） | 仅复习会话有打分+简单汇总 | P1 设计系统 → P3 学习系统 |
| 玻璃拟态标签页 + LiquidDock「应用于所有按钮」 | 无（现有纯 CSS 扁平卡片） | P1（需确认 minSdk 26 / API 33 降级方案） |
| 打卡、积分 | 仅有 `daily` + `streak` 计数，无积分/奖励 | P3 |
| 日历提醒 / 学习计划 | 无通知/提醒/计划表 | P3（需 `AlarmManager` + `POST_NOTIFICATIONS`） |
| 安卓桌面小组件（AppWidget） | 无 | P3 之后单独评估（必须原生） |
| 历史上的今天 / 每日知识 / 每日美句 / 双语新闻 | 仅 15 篇静态短文 + 49 RSS 源 | P3/P4（公共内容模块 + 数据源选型） |
| 语音转文字 + 发音评判 | 仅系统 TTS 朗读，无 ASR/评测 | 未排期（避开谷歌识别→离线模型或国内引擎；需录音权限与评测方案） |
| 拼、写、读、评针对性练习 | 仅词卡 4 档自评，无拼写/听写/朗读题 | P3/P4 |
| 学习笔记电子化（OCR + 去噪 + 分类 + AI 规范总结 → 个人文库） | 有 OCR 取词 + 图库笔记/地点备注，无笔记库 | P3 数据模型 → P4 AI |
| AI 个人 API 接入 | 无（所有请求是 GET/表单抓取） | P4（用户最看重，可讨论前移） |
| 备份：本地 / 网盘 / QQ / WebDAV | 仅本地 JSON 导出导入 | P2 本地；P6 WebDAV；QQ/网盘暂无开放方案 |