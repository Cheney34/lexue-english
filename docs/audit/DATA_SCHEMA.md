# 数据模型与存储（DATA SCHEMA）

- 基线：`main` @ `92b2353`（v1.3.1）
- 证据：`app/assets/www/js/store.js`（DB/设置/导出导入）、`dict.js`/`view-dict.js`（词库与自定义词书）、`feed.js`（订阅）、`reader.js`（正文缓存）、`translate.js`（翻译缓存）、`util.js`（uid/dayKey）
- 迁移含义：蓝图 Phase 2 的「LegacyBackup DTO」必须覆盖 **IndexedDB 5 个 store + localStorage `wp.settings` + 6 个 meta 键**；现有 `exportAll()` 只覆盖其中一部分（见 §4）。

## 1. IndexedDB：`wordpalace`，版本 1

打开超时 7 秒（`IDB_TIMEOUT=7000`），失败/超时/阻塞后进入「内存模式」（`Store.memoryMode=true`，功能可用但不落盘）。文档主源 `https://appassets.local`（`MainActivity.loadStartPage` → `shouldInterceptRequest` 映射 `assets/www`）。

### 1.1 `images`（keyPath: `id`；索引：`createdAt`、`tags`(multiEntry)）

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | string | `img_<base36 时间戳><5 位随机>`（`U.uid('img')`） |
| `dataUrl` | string | `data:image/jpeg;base64,…`，最长边 1400px、JPEG 质量 84（`ImageUtil.MAX_EDGE=1400`） |
| `title` | string | 默认 `''` |
| `tags` | string[] | 默认 `[]`（默认标签来自 `settings.tags`） |
| `note` | string | 默认 `''` |
| `ocrText` | string | 最近一次 OCR 全文（默认 `''`） |
| `words` | string[] | 从该图识别/挂载的单词（默认 `[]`） |
| `palaceId` | string | 所属宫殿 id（默认 `''`） |
| `createdAt` | number | epoch ms |

### 1.2 `palaces`（keyPath: `id`；索引：`createdAt`）

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | string | `pal_…` |
| `name` | string | 宫殿名（默认「未命名宫殿」） |
| `desc` | string | 描述 |
| `loci` | Locus[] | 地点桩数组，顺序即用户可调的顺序 |
| `createdAt` | number | |

`Locus = { id: "loc_…", title: "地点 N", imageId: string, words: string[], note: string }`

- `words` 元素是**单词字符串**（小写词形，如 `abandon`），不是词卡对象；词卡详情通过 `cards[word]` 查。
- 一个图片可在多个宫殿出现（`openLocus → pickFromGallery` 只按「已在宫殿」提示、不阻止）；`images.palaceId` 仅记录最近归属。

### 1.3 `cards`（keyPath: `id`；索引：`due`、`word`、`createdAt`）

| 字段 | 类型 | 默认 | 说明 |
|---|---|---|---|
| `id` | string | — | `word.toLowerCase()`（主键） |
| `word` | string | — | 原大小写词形 |
| `phonetic` | string | `''` | 音标 |
| `trans` | string | `''` | 中文释义 |
| `note` | string | `''` | 笔记 |
| `source` | string | `manual` | `manual` / `book` / `palace`（宫殿来源经 `wordSheet({palaceId})` 传入） |
| `bookId` | string | `settings.bookId` | 建卡时词书 |
| `imageIds` | string[] | `[]` | 关联图片 |
| `palaceId` | string | `''` | 关联宫殿 |
| `ease` | number | `2.5` | SM-2 难度因子（下限 1.3） |
| `interval` | number | `0` | 间隔天数 |
| `reps` | number | `0` | 连续答对次数 |
| `lapses` | number | `0` | 遗忘次数 |
| `state` | string | `new` | `new` / `learning` / `review` |
| `due` | number | `now` | 下次到期 epoch ms |
| `lastReview` | number | `0` | 上次复习时间 |
| `createdAt` | number | `now` | |

`upsertCard(word, extra)` 仅合并 `trans/phonetic/note/imageIds(并集)/palaceId`，不改调度字段。

**SM-2 变体（`applyReview(card, grade)`，grade 0..3 → q=[2,3,4,5]）**

```
q < 3:  lapses++ ; reps=0 ; interval=0 ; state='learning' ; due=now+10min
q >= 3: reps++ ; state∈{new,learning} → 'review'
        reps==1 → interval=1 ; reps==2 → interval=6 ; else interval=round(interval*ease)
        grade==3（简单）→ interval=round(interval*1.3)，最小 1
        due = now + interval*86400000
ease = max(1.3, ease + (0.1 - (5-q)*(0.08 + (5-q)*0.02)))
```

会话层（`view-review.js`）：忘记（grade 0）时把更新后的卡片再 push 到队尾，本场均可能重考；`bumpDaily('reviewed',1)` 每次打分，`wasNew` 时追加 `bumpDaily('learned',1)`。

### 1.4 `daily`（keyPath: `d`）

| 字段 | 类型 | 说明 |
|---|---|---|
| `d` | string | `YYYY-MM-DD`（**设备本地时区**，`U.dayKey`） |
| `reviewed` | number | 当日复习次数 |
| `learned` | number | 当日新学卡片数 |
| `correct` | number | 字段存在但**当前代码从未写入**（`bumpDaily('correct')` 无调用点），迁移时保留恒 0 |

`streak()`：取 `reviewed>0` 的日期集合，今天没有则从昨天开始往回数；`mastered` = `interval >= 21`；`recentDaily(days)` 固定 7 天补零。

### 1.5 `meta`（keyPath: `k`，值为 `v` 对象）

| `k` | `v` 结构 | 写入方 | 现有导出是否包含 |
|---|---|---|---|
| `cbooks` | `[{ id, name, desc, color, words: [[word, phonetic, trans], …] }]`（最多 20,000 词/本；同名词书导入时原位覆盖） | `view-dict.js` 导入、`dict.js` 读取 | ✅（作为 `books` 导出） |
| `feeds` | `{ fetchedAt:number, sources:{ [feedId]: { ok, at, items:[{id, feed, title, link, desc, date}], note?, raw?, invalid?, timedOut?, error? } }, lastResult?:{at,total,ok,items,reasons:[{id,name,err,raw}]} }` | `feed.js refreshAll` | ❌ |
| `read` | `{ ids: { [itemId]: timestamp } }`；`itemId = hash(link||title)`（`Feed.hash`） | `feed.js markRead/markAllRead` | ❌ |
| `star` | `{ ids: { [itemId]: timestamp } }` | `feed.js toggleStar` | ❌ |
| `fulltext` | `{ docs: { [itemId]: { …blocks…, at:number } } }`；上限 `FULLTEXT_CAP=40`，按 `at` LRU 淘汰 | `reader.js putFulltext` | ❌ |
| `tr` | `{ [chunkKey]: zh }`；上限 `CACHE_CAP=600`，按插入序淘汰最旧 | `translate.js remember/saveSoon`（1.5s 防抖写入） | ❌ |

> `tr` 的 key 由 `translate.js` 生成（块文本键，需在迁移时查看 `remember` 调用处取确切 key 规则）；`feeds.sources` 只含**用户已订阅**源的结果，不存目录里的其他源。

## 2. localStorage：`wp.settings`（唯一业务键）

`DEFAULT_SETTINGS`（`store.js`）：

| 键 | 默认 | 含义 |
|---|---|---|
| `bookId` | `cet4` | 当前词书 |
| `ttsRate` | `1` | 语速 |
| `ttsMode` | `auto` | `auto` 优先英文发音 / `system` 系统默认语音 |
| `autoSpeak` | `true` | 翻卡自动发音 |
| `onlineDict` | `true` | 联网查词 |
| `dailyNew` | `20` | 每日新词上限（会话补新词最多 30） |
| `dailyLimit` | `120` | 每次复习会话队列上限 |
| `showCue` | `true` | 显示提示 |
| `autoFeed` | `true` | 进入阅读页自动刷新订阅 |
| `lang` | `auto` | `auto` / `zh-Hans` / `zh-Hant` / `en` |
| `theme` | `auto` | `auto` / `light` / `dark` |
| `feeds` | `null` | 旧字段（当前订阅主体在 `meta.feeds`） |
| `blocked` | `[]` | 订阅屏蔽词 |
| `readerFont` | `17` | 阅读字号 |
| `readerHl` | `true` | 阅读高亮 |
| `tags` | `['客厅','厨房','卧室','书房','通勤','自然','人物']` | 默认图片标签（数据，不随语言变化） |

> 已复核：`theme.js` 只读 `settings.theme`（写 `html[data-theme]`），仓库内没有第二个 `localStorage` 业务键（除诊断探针 `wp.diag.probe`）；也**没有**强调色/字号缩放设置。

## 3. 只读资产数据（随 APK）

| 文件 | 结构 | 规模 |
|---|---|---|
| `assets/data/words.json` | `{ v, count, w:[word], p:[phonetic], t:[trans], g:[tag], r:[rank] }`（列式，同一下标对齐） | v1，26,202 词；2.01 MB raw / 0.82 MB gzip；标签字母 `z g 4 6 k i t r o c` |
| `assets/data/books.json` | `{ v:1, books:[{ id, name, … }] }` | 10 本：core/zk/gk/cet4/cet6/ky/ielts/toefl/gre/oxford |
| `assets/data/articles.json` | `{ articles:[{ … , level:1..3, topic, … }] }` | 15 篇（每级 5 篇） |
| `assets/data/feeds.json` | `{ updatedAt, categories:[{ id, name, items:[{…, cn?}] }] }` | 7 类 / 49 源 / 39 源标记 `cn`；默认启用 `bne, xinhua-en, ecns, hn-best` |
| `assets/www/version.json` | `{ version, versionCode, buildDate, …changelog }` | 与根 `version.json` 字节一致；1.3.1 / 10 |
| `assets/tessdata/eng.traineddata` | Tesseract fast 英文模型 | 4.11 MB |

## 4. 现有备份格式与缺口（迁移的关键输入）

```json
{
  "v": 1,
  "exportedAt": 1790000000000,
  "settings": { /* 当前 settings 对象，含 feeds/blocked/tags… */ },
  "cards": [ /* 全部 cards */ ],
  "images": [ /* 全部 images（含 base64 dataUrl） */ ],
  "palaces": [ /* 全部 palaces */ ],
  "books": [ /* meta.cbooks，或 [] */ ]
}
```

- **导出路径**：`Store.exportAll()` → JSON → `view-dict.js doExport()` 用 `<a download>` 触发浏览器下载（WebView `DownloadListener` 接住后落盘/系统下载；失败则复制到剪贴板）。
- **导入**：`doImport()` 选 JSON → `Store.importAll(str)` → 对 `cards/images/palaces` 逐个 `put`，`books` 非空才覆盖 `meta.cbooks`；**无事务、无校验、无版本判断、无回滚**；**`settings` 被忽略**；`daily` 和四个 meta 缓存键**不在导出内**。

**迁移必须覆盖但现格式没有的数据（用户真实数据可能丢失的清单）**

1. `daily`（打卡/连续天数/学习统计）——**不在导出，导入也不清**。
2. `meta.read` / `meta.star` / `meta.feeds`（已读、收藏、订阅缓存与订阅列表本身）。
3. `meta.fulltext`（已缓存的正文）、`meta.tr`（翻译缓存，可丢弃）。
4. `wp.settings`（导出里有但导入不还原）。
5. `images` 的 base64 体积：每张 1400px JPEG 约 150–400 KB，转 base64 + JSON 后更大；几十张图就会让单文件备份到几十 MB。

## 5. 数据迁移建议（供 Phase 2 参考，不在本阶段实现）

- 新迁移器读源 = **IndexedDB 全量 + localStorage `wp.settings`**，而不是只吃旧 `exportAll()` 的 JSON；旧 JSON 作为「离线备份入口」兼容读取。
- 生成 `LegacyBackup` DTO 后先 dry-run 出摘要（各表条数、冲突 `card.id`、图片总数与字节数、异常记录），用户确认后再事务导入 Room；源数据不动。
- `daily → 打卡/统计`、`meta.read/star/feeds → 订阅已读状态与缓存`（缓存可只迁 read/star，feeds 缓存按「可重新抓」处理——需用户确认）。
- 图片建议从 dataURL 拆到应用私有文件 + Room 存路径/哈希；拆分前后要做逐张校验，旧数据保留 N 天。
- 算法金样：从旧 `applyReview` 抽 50–100 组 `(ease, interval, reps, lapses, state, grade)` → 期望输出（`interval/due/reps/state/ease`），新实现必须逐项相等（`due` 用注入时钟比较）。