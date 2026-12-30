# JS ⇄ 原生桥清单（BRIDGE INVENTORY）

- 基线：`main` @ `92b2353`；证据：`app/java/com/wordpalace/app/Bridge.java`（770 行）、`MainActivity.java`、`Tts.java`、`Ocr.java`、`app/assets/www/js/bridge.js`（330 行）
- 注入方式：`MainActivity.java:95` `web.addJavascriptInterface(bridge, "NativeBridge")`；JS 侧统一封装为 `window.Bridge`（`bridge.js`），原生不可用时自动降级为 Web 实现（浏览器可调试）。
- 异步约定：**`callId` 必须是第一个参数**；原生完成后 `main.post(() -> web.evaluateJavascript("window.__nb('c1','{...json...}')"))` 回调；JS `pending` 表 + `setTimeout` 超时保护（默认 60s）。
- `tools/check_bridge.py` 自检（构建第 2.5 步执行，本机实测通过）：**桥接契约比对 17 处调用，原生方法 18 个**；提示 `exitApp` 在 JS 侧未使用；异步方法首参均为 `callId`。

## 1. 18 个 `@JavascriptInterface` 方法

| # | 原生签名（Bridge.java） | 同步/异步 | 参数 | 返回 | JS 侧封装 / 主要调用点 |
|---|---|---|---|---|---|
| 1 | `String platform()` | 同步 | — | JSON：`{name:"android", sdk, release, model, brand, version:"1.0", abi, tts, ocr:true}` | `Bridge.platform()`（缓存）；`app.js`、`ui-kit.js`、`view-dict.js`、`diag.js` |
| 2 | `void toast(String msg)` | 同步 | msg | 无 | `Bridge.toast` |
| 3 | `void vibrate(int ms)` | 同步 | ms | 无 | `Bridge.vibrate(ms)`（浏览器回退 `navigator.vibrate`） |
| 4 | `void copy(String text)` | 同步 | text | 无 | `Bridge.copy` |
| 5 | `void openExternal(String url)` | 同步 | url | 无 | `Bridge.openExternal`；`MainActivity.handleNav` 拦外部链接 |
| 6 | `void exitApp()` | 同步 | — | 无 | **JS 未使用**（`check_bridge.py` 提示；可为清理候选） |
| 7 | `boolean isSystemDark()` | 同步 | — | `Configuration.uiMode` 是否夜间 | `theme.js nativeDark()`（解决部分 ROM `prefers-color-scheme` 不准） |
| 8 | `void speak(String text, float rate)` | 同步 | text, rate | 无 | `Bridge.speak(text, rate)`；`view-review.js`、`ui-kit.js` 等 10 处调用 |
| 9 | `void stopSpeak()` | 同步 | — | 无 | `Bridge.stopSpeak` |
| 10 | `String ttsInfo()` | 同步 | — | JSON：`{available, engineReady, mode, engine, language, note…}` | `Bridge.ttsInfo()` 解析；设置/诊断 |
| 11 | `void setTtsMode(String mode)` | 同步 | `auto`/`system` | 无 | `Bridge.setTtsMode` |
| 12 | `void openTtsSettings()` | 同步 | — | 无 | `Bridge.openTtsSettings`（跳系统 TTS 设置） |
| 13 | `void pickImages(String callId, String source)` | 异步 | callId; `source`∈`camera`/`gallery`（字符串） | `{ok, images:[{dataUrl}]}`（已压缩 1400px/JPEG 84）或 `{ok:false,error}` | `Bridge.pickImages(source)`，超时 180s；`view-gallery.js`、`view-scan.js` |
| 14 | `void pickTextFile(String callId, String mime)` | 异步 | callId; mime | `{ok, name, bytes, text}`；**>4MB 报错**；编码 sniff（`Net.sniffXmlEncoding` + `decodeWithFallback`） | `Bridge.pickTextFile`，超时 180s；OPML 导入 |
| 15 | `void saveFile(String callId, String name, String text, String mime)` | 异步 | callId; name, text, mime | `{ok, name, path, uri?}`；API29+ 走 MediaStore「下载」无需权限；老人机落 `getExternalFilesDir` | `Bridge.saveFile`，超时 30s；OPML 导出 |
| 16 | `void ocr(String callId, String dataUrl)` | 异步 | callId; dataUrl | `{ok, text}` / `{ok:false,error}`；Tesseract `eng.traineddata`，两 ABI 原生库 | `Bridge.ocr(dataUrl)`，超时 120s；`view-scan.js`、`view-gallery.js` |
| 17 | `void http(String callId, String method, String url, String headersJson, String body)` | 异步 | callId; method, url, headers JSON 串, body | `{ok, status, body?, error?}`；`HttpURLConnection`；**连接 2.5s + 读 2s**；GET/POST；**响应上限 4MB**；带浏览器化请求头；支持自定 headers | `Bridge.http(url, {method, headers, body, timeoutMs})`，默认超时 6s；调用方 4 个文件：`feed.js`(2)、`dict.js`、`translate.js`、`diag.js` |
| 18 | `void webFetch(String callId, String url)` | 异步 | callId; url（仅 http/https） | `{ok, status, via:"webview", body≤900,000 字符}`；`FETCH_WATCHDOG_MS=6000` | `Bridge.webFetch(url, {timeoutMs})` 默认 7s；调用方 5 个文件：`feed.js`、`dict.js`、`reader.js`、`translate.js`、`diag.js` |

**同步/异步计数**：同步 12 个（1–12），异步 6 个（13–18）。

## 2. 超时配对（改任何一个都要成对改）

| 链路 | JS 预算 | 原生真实上限 / 看门狗 | 位置 |
|---|---|---|---|
| 订阅直连 | `DIRECT_BUDGET=5500ms`（调用 `Bridge.http` 时 `timeoutMs=5000`） | 连接 2500 + 读 2000 = 4500ms | `feed.js:36-46,431`；`Net.java:86-87` |
| 订阅兜底（隐藏 WebView） | `WEBVIEW_BUDGET=7000ms`（调用 `timeoutMs=6000`） | `FETCH_WATCHDOG_MS=6000` | `feed.js:37,446-450`；`Bridge.java:573` |
| 单源总预算 | `SOURCE_BUDGET=10000ms`，`HARD_TIMEOUT=14000ms` | — | `feed.js` |
| 在线查词 | `ONLINE_BUDGET`（总 deadline） | 同上 `Net` | `dict.js` |
| 翻译 | 各请求走 `Bridge.http` 默认/自定义 | 同上 | `translate.js` |
| 通用异步 | 默认 60000ms；pickImages 180s、ocr 120s、pickTextFile 180s、saveFile 30s | — | `bridge.js call()` |

> 已知漂移：`test/test-runner.js:1623` 仍断言 `Feed.budget.direct === 7500`，而 `feed.js` 已改为 5500（注释写明「现在只给 5 秒」）。**这是测试过时，不是代码缺陷**；Phase 1 前应更新测试或同步文档。

## 3. 隐藏 WebView 抓取通道（`webFetch`）

- 宿主：`MainActivity` 的容器 `host.addView(v, 0, 1×1px)`，`Bridge.ensureFetchView()` 懒创建，单例；**串行队列**（一次只跑一个 job）。
- 设置：`javaScriptEnabled=true`、`domStorage=false`、`allowFileAccess=false`、`supportZoom=false`、`blockNetworkImage=true`、`MIXED_CONTENT_ALWAYS_ALLOW`（因主页面是 https://appassets.local 而订阅源含 http）、背景透明。
- 取回：`onPageFinished` → `document.documentElement.outerHTML` → 截断 900,000 字符 → 回 `{ok, status, via:'webview', body}`；HTTP 错误码由 `onReceivedHttpError` 记录（默认 200）。
- **该 WebView 未注入任何 JS Bridge**，也不开 DOM Storage → 远程页面脚本无原生能力。

## 4. WebView 宿主与安全边界

| 项 | 现状 |
|---|---|
| 主页面协议 | 全部经 `shouldInterceptRequest` 从 `assets/www` 提供为 **`https://appassets.local`**（`NEW_LOCAL`）；不联网加载主页面 |
| 主 WebView 设置 | `allowFileAccess=false`、`allowContentAccess=false`（`MainActivity` 77-78） |
| 外部导航 | `handleNav`：非 `appassets.local` 一律交给系统浏览器 `openExternal`，主 WebView 不加载远程页面 |
| 权限 | 仅 `INTERNET` + `ACCESS_NETWORK_STATE`；无 CAMERA/存储/录音（相机用系统 `TakePicture` + `CaptureProvider` ContentProvider，不拿 CAMERA 权限） |
| 网络明文 | `network_security_config`：`cleartextTrafficPermitted=true`（全局允许 http，订阅源里有 http 站点；`aapt2 badging` 实测 `usesCleartextTraffic` 生效） |
| 备份 | Manifest `android:allowBackup="true"`（未配 `dataExtractionRules`/`fullBackupContent`）→ 系统自动备份可能带走 IndexedDB/localStorage 数据 |
| 导出文件 | `saveFile` 在 API 29+ 直接写系统「下载」目录（用户可见）；≤28 写应用外部目录 |

## 5. 迁移要点（Phase 1–4）

1. **契约冻结**：18 个方法 + `window.__nb` 回调协议是旧 JS 与旧代码的唯一耦合面。新 Compose 壳在 Phase 1 先通过 `AndroidView(WebView)` 复用同一 `Bridge`，即可让旧前端原样运行——不需要重写任何 JS。
2. `check_bridge.py` 依赖 `app/java/.../Bridge.java` 与 `app/assets/www/js/bridge.js` 的**正则匹配**（`NATIVE_METHODS` + JS `call('name'` 调用），若新工程拆包/改路径，脚本会失效，应迁到 Gradle 任务或 KGP 测试。
3. **AI 接入不要塞进 `Net.request`**：`Net` 固定 2.5s/2s 超时、4MB 上限、无流式；P4 需要独立网络层（OkHttp/Ktor）与 Provider 接口，见蓝图 `AI_INTEGRATION.md`。
4. 同步方法（`platform/ttsInfo/isSystemDark`）在 Compose + 新 Bridge 中容易变成主线程阻塞点（`platform()` 读 Build 字段，开销小；`ttsInfo()` 可能查 TTS 引擎状态）→ 新桥建议全部异步化或缓存。
5. `exitApp` 当前无人调用；新设计中退出动作由系统返回键管理，可删。
6. 任何新加的原生能力（通知、录音、小组件数据同步）都要先更新 `check_bridge` 的契约清单，再写 JS 调用，避免「JS 调了、原生没有」的漂移。