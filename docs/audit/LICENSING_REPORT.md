# 许可与合规审计（LICENSING REPORT）

- 审计对象：`https://github.com/Cheney34/lexue-english`，`main` @ `92b23534050491b9242238caa43ea87bd93d7e96`（2026-11-18，README：下载表补 v1.3.1）
- 审计日期：2026-12-30（Phase 0，只读审计）
- 证据来源：仓库 `LICENSE`、`LICENSES/*`、`THIRD_PARTY_NOTICES.md`、`README.md` 第八/十二节、源码文件头注释、构建产物 APK 的实际内容

## 1. 本项目代码

| 项 | 内容 |
|---|---|
| 文件 | `LICENSE` |
| 许可 | MIT |
| 版权 | Copyright (c) 2026 Cheney34 |
| 商用 | 允许（需保留版权与许可声明） |
| 义务 | 在「所有副本或实质部分」中保留版权声明与 MIT 许可全文 |

**合规缺口（中）**：对基线 APK 做 zip 列表检查，**没有任何 `LICENSE`／`NOTICE`／`THIRD_PARTY` 文件进入 APK**（`assets/` 下仅有 `data/*`、`tessdata/eng.traineddata`、`www/*`），「关于」页也没有开源许可入口（`view-dict.js` 关于卡片只有版本号/词库数/引擎/诊断/更新日志）。MIT 与 Apache-2.0 都要求在分发物中附带许可文本 → 重制时可顺带修复（建议：APK 内置 `assets/licenses/` + 设置页「开源许可」页）。

## 2. 随 APK 分发的第三方组件

| 组件 | 载体 / 路径 | 许可 | 许可文件 | 商用 | 主要义务 | 风险 |
|---|---|---|---|---|---|---|
| ECDICT | `app/assets/data/words.json`（26,202 词，列式格式 v1）、`books.json`（10 本词书） | MIT | `LICENSES/ECDICT-LICENSE.txt` | 可 | 保留版权+许可声明；标注修改（本项目做了裁剪与格式转换） | 低 |
| Tesseract4Android 4.9.0（文档声明版本；仓库内为 `prebuilt/lib/*/*.so`，`tools/fetch_deps.sh` 从 jitpack 重新拉取） | `libtesseract.so`（两 ABI） | Apache-2.0 | `LICENSES/Tesseract4Android-LICENSE.txt` | 可 | 许可副本、NOTICE（如有）、标明改动 | 低；**版本未能从二进制独立验证**（只有文档声明），建议在构建记录中固化来源与哈希 |
| Tesseract（libtesseract） | 同上 `.so` | Apache-2.0 | `LICENSES/Tesseract-LICENSE.txt` | 可 | 同 Apache-2.0 | 低 |
| Leptonica | `libleptonica.so` | BSD-2-Clause | `LICENSES/Leptonica-LICENSE.txt` | 可 | 保留版权/条件/免责声明 | 低 |
| tessdata_fast（`eng.traineddata`，4,113,088 字节） | `app/assets/tessdata/eng.traineddata` | Apache-2.0 | `LICENSES/tessdata_fast-LICENSE.txt` | 可 | 许可副本 | 低 |
| libjpeg-turbo | `libjpeg.so` | BSD-3-Clause + IJG + zlib（三重） | `LICENSES/libjpeg-turbo-LICENSE.md` | 可 | 保留三类声明 | 低 |
| libpng | `libpngx.so` | libpng-2.0 | `LICENSES/libpng-LICENSE.txt` | 可 | 保留声明 | 低 |
| Google Material Symbols 图标（README 声明为手写 SVG 选取） | `index.html`、`view-*.js` 内联 SVG | Apache-2.0 | 仓库无单独文件 | 可 | 许可副本；**不得暗示 Google 背书** | 低 |
| 系统字体 | 不打包 | — | — | — | — | 无 |

`THIRD_PARTY_NOTICES.md` 列出 6 类（ECDICT、libjpeg-turbo、libpng、Tesseract4Android、Tesseract、Leptonica），与 `LICENSES/` 下 7 个文件对得上；`tessdata_fast` 有许可文件但未列入 NOTICE 表 → 小瑕疵。

## 3. 原创内容与不随包分发的内容

| 内容 | 说明 | 许可判断 |
|---|---|---|
| `app/assets/data/articles.json` | 15 篇原创分级短文（3 级 × 5 篇，10 个主题） | 本项目原创，归作者，风险低；重制时要确认作者即版权人（自用/署名） |
| `app/assets/data/feeds.json` | 49 个 RSS 源的名称/URL/分类/简介（无正文） | 仅元数据，不入库正文；运行时抓取内容只落设备本地缓存（`meta.feeds`） |
| `screenshots/*.png` | 20 张界面截图 | 自产素材 |
| `tools/xlsx_to_book.ps1` 等工具脚本 | 作者自写 | MIT |

## 4. 运行时调用的第三方网络接口（不在仓库内，但合规需关注）

| 接口 | 位置 | 用途 | 说明 |
|---|---|---|---|
| 有道 `suggest` / `jsonapi` | `dict.js` `online()` | 联网补充查词 | 无 key；受对方服务条款与风控约束，可能限流/封禁 |
| dictionaryapi.dev | `dict.js` | 英文释义兜底 | 免费公开接口 |
| MyMemory / Google `gtx` | `translate.js` | 中英对照翻译 | 非官方接口，额度与稳定性无 SLA；gdpr 等数据出境问题需自评 |
| 49 个 RSS 源 + 任意用户自加源 | `feed.js` | 订阅抓取 | 只做个人阅读展示；如做公共分发/聚合需另评版权 |

**结论**：接口均为运行时调用，不改变仓库 MIT 许可，但若未来公开商用，需逐项替换为有明确条款的官方 API（这也正是「接入个人 AI API」时要用 OpenAI-compatible Provider 抽象的原因之一）。

## 5. 设计参考（非代码依赖）

- `prof18/feed-flow`（Apache-2.0）：`feed.js` 文件头写明「架构参考……未复制其源码」。保留该引用即可；若 Phase 1 后真复制其代码，需按 Apache-2.0 补 NOTICE。
- 重制参考 `sanidhyy/duolingo-clone`（Next.js/React 全栈）：**只可参考交互与布局思路**，素材/插图/图标不得直接搬；且 Duolingo 的猫头鹰形象、绿鸟、品牌名是商标，不能出现在成品里。
- `allenyelger-hash/LiquidDock`（Compose 库）：**许可证在仓库页面未能确认**（无明确 LICENSE 文件），引入前必须先核实；若无许可，只能按公开博文思路自行实现玻璃效果。

## 6. 重制期新增依赖的许可预检（Phase 1–4 用）

| 依赖 | 许可（常识判断，引入前以实际包为准） |
|---|---|
| Kotlin / kotlinx-coroutines / AndroidX Compose / Material3 / Room / DataStore | Apache-2.0 |
| 网络库（如 OkHttp/Ktor，若用） | Apache-2.0 |
| 离线语音识别（若走 sherpa-onnx / Vosk 等） | 代码 Apache-2.0；**模型（如中文/英文模型）许可各自不同，必须逐个核对** |
| 语音评测（若接第三方 API） | 按其条款，可能要商用授权 |
| AI Provider（用户个人 API） | 合规责任在用户账号侧；App 内只存自填配置 |

## 7. 待办与需确认事项

1. **（必做）** 重制版把 `LICENSES/` + `THIRD_PARTY_NOTICES.md` 打进 APK，并加「开源许可」页。（违反现有 MIT/Apache 义务，属于现版本就存在的缺口）
2. 记录 `prebuilt/lib/*.so` 的确切来源、版本、SHA-256（当前只有 README 的「Tesseract4Android 4.9.0」一句话）。
3. 确认 `articles.json` 的版权归属与是否允许在重制版继续使用。
4. LiquidDock、duolingo-clone 素材、语音模型三处许可逐项核实后再动代码。