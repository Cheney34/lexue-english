# 构建与测试基线（BUILD BASELINE）

- 基线仓库：`https://github.com/Cheney34/lexue-english`，分支 `main`，HEAD `92b23534050491b9242238caa43ea87bd93d7e96`（2026-11-18，「README：下载表补 v1.3.1，源码快照标为 1.3.1」）；上游仅 3 个提交，标签 `v1.3.1 → be1b8be`，`v1.2.2/v1.2.3/v1.2.4/v1.3.0 → 3da17b9`（四标签同一提交）。
- 审计环境：Linux x86_64 沙箱（用户 `user`，无 root；工作目录 `/home/user/Doubao/chats/38462744059239426/lexue-english`）。
- 完整构建日志：`docs/audit/build_baseline.log`（41 行）。

## 1. 环境准备（审计时新增，不随仓库提交）

原环境只有 JRE 11（有 `jjs`/`keytool`，**没有 `javac`**）和 Python/Node，没有 Android SDK。审计时补装：

| 工具 | 做法 | 版本实测 |
|---|---|---|
| JDK | `curl` Temurin 17 tarball（api.adoptium.net → GitHub）解压到 `/home/user/.devtools/jdk-17.0.21.1+2` | `javac 17.0.21.1`（以 `-source 8 -target 8` 编译通过；README 原用 Zulu 8） |
| Android SDK build-tools | `https://dl.google.com/android/repository/build-tools_r34-linux.zip`（zip 内目录名 `android-14`，重命名为 `build-tools/34.0.0`） | `aapt2 2.19-10229193`、`d8`、`apksigner`、`zipalign` |
| Android platform | `platform-34-ext7_r03.zip` → `platforms/android-34` | `android.jar` 26 MB |
| Pillow | 已装 | 10.4.0（`tools/make_icon.py` 依赖） |
| Chromium / Node（仅复现浏览器测试用） | 已装 | Chromium 146.0.7680.31 / Node v22.24.0 |
| Python | 已装 | 3.12.11 |

- SDK 根：`ANDROID_HOME=/home/user/.devtools/android-sdk`
- 审计签名密钥（仅本次构建用，**不是发布密钥，不可复用**）：`/home/user/.devtools/wp-audit.jks`（`WP_KEYSTORE_PATH` 指向仓库外，仓库内未生成 `keystore.jks`）
- **未执行** `tools/fetch_deps.sh`：仓库已带 `prebuilt/lib/{arm64-v8a,armeabi-v7a}/{libtesseract,libleptonica,libjpeg,libpngx}.so`（13 MB）与 `libs/tesseract4android.jar`（49,997 字节，仅编译 `Ocr.java` 用）。

## 2. 构建命令与结果

```bash
cd /home/user/Doubao/chats/38462744059239426/lexue-english
export ANDROID_HOME=/home/user/.devtools/android-sdk
export JAVA_HOME=/home/user/.devtools/jdk-17.0.21.1+2
export PATH="$JAVA_HOME/bin:$PATH"
export WP_KEYSTORE_PASS=auditpass123456 WP_KEYSTORE_ALIAS=auditkey
export WP_KEYSTORE_PATH=/home/user/.devtools/wp-audit.jks
bash build.sh
```

结果：**退出码 0**，7 步全部通过（图标 → aapt2 compile → 桥接契约自检 → aapt2 link → javac → d8 → zip → zipalign+签名）。

| 产物属性 | 值 |
|---|---|
| 文件 | `lexue-english/乐学英语-v1.3.1.apk`（仓库根，已被 `.gitignore` 忽略，未提交） |
| 大小 | **9,129,175 字节（8.71 MiB）** |
| SHA-256 | `d9cf8885f9a316e8a6f117403766d772627e1a5994ad397f10f91a0306745e40` |
| package | `com.wordpalace.app`（未改） |
| versionCode / versionName | `10` / `1.3.1` |
| minSdk / targetSdk / compileSdk | `21` / `34` / `34` |
| 权限 | `INTERNET`、`ACCESS_NETWORK_STATE` |
| 原生 ABI | `arm64-v8a`、`armeabi-v7a` |
| 签名方案 | v1 ✓ v2 ✓ v3 ✓（`apksigner verify`） |
| classes.dex | 92,088 字节（构建脚本自带核对通过） |

### APK 体积构成（zip 条目，压缩后）

| 分组 | 原始 | 压缩后 |
|---|---|---|
| `libtesseract.so` ×2 ABI | 7.17 MB | 3.17 MB |
| `libleptonica.so` ×2 | 5.04 MB | 2.44 MB |
| `eng.traineddata` | 4.11 MB | 1.97 MB |
| `words.json` | 2.01 MB | 0.82 MB |
| `libjpeg.so` ×2 | 0.44 MB | 0.25 MB |
| `libpngx.so` ×2 | 0.38 MB | 0.20 MB |
| `assets/www`（html/css/js/version，21 个文件） | 0.64 MB | 0.20 MB |
| `classes.dex` | 0.09 MB | 0.04 MB |
| 其他（data/feeds/articles/books、res、arsc、META-INF） | <0.1 MB | <0.1 MB |
| 合计（46 个 entry） | — | **9.13 MB** |

- **一致性核对（替代 `verify_apk.ps1`，本机无 PowerShell）**：APK 内 `assets/www/` 21 个文件与工作树**逐字节一致**（0 缺失 / 0 差异）；`aapt2 dump badging` 确认包名/版本/权限/明文 HTTP 配置。
- **许可文件不在 APK**（zip 中无 LICENSE/NOTICE，详见 `LICENSING_REPORT.md`）。

### 构建副作用（已还原）

`build.sh` 每次运行会改动 **2 个被 git 跟踪的生成文件**：

1. `app/res/values/strings.xml`：`build.ps1`→`build.sh` 注释 + CRLF→LF（5 行变更）。
2. `app/res/mipmap-hdpi/ic_launcher.png`：`tools/make_icon.py` 用 Pillow 10.4 重新编码，929→888 字节；**像素逐点比对无差异**（仅编码不同）。

构建后已 `git checkout -- app/res/mipmap-hdpi/ic_launcher.png app/res/values/strings.xml` 还原，`git status` 干净。→ 说明现有 `build.sh` 在此环境下不是字节级可复现构建；`make_icon.py` 的 PNG 输出依 Pillow 版本而变。

## 3. 测试基线（全部为本机 2026-12-30 实测）

| 测试 | 运行方式 | 结果 | 备注 |
|---|---|---|---|
| 桥接契约静态检查 | `python3 tools/check_bridge.py` | ✅ 17 处 JS 调用 vs 18 个原生方法，全部一致；`exitApp` 未使用 | build.sh 第 2.5 步同样执行 |
| 单词书单元测试 | `jjs -scripting tools/test-dict-books.js` | ✅ 25 / 25 通过（`TEST-DONE: 0 failure(s) of 25 checks`） | JDK 17 的 jjs（有 Nashorn 移除警告） |
| 联网查词单元测试 | `jjs -scripting tools/test-dict-online.js -- "$PWD/app/assets/www/js/dict.js"` | ✅ 34 / 34 通过 | **Linux 上必须显式传 dict.js 路径**；不传会因 `__FILE__` 是相对路径报 `tools/app/assets/www/js/dict.js is not a File`（脚本跨平台小 bug，非产品问题） |
| 翻译单元测试 | `jjs -scripting tools/test-translate.js` | ✅ 24 / 24 通过 | 产出 `tools/_translate-test-result.txt`、`tools/_dict-test-result.txt`（gitignored） |
| 桥接契约测试（浏览器） | 临时复现环境打开 `/bridge-contract.html` | ✅ 9 / 9 通过，0 errors | 见 §4 |
| 前端功能断言（打桩模式 `test-runner.js`） | 临时复现环境打开 `/index.html` | ⚠️ **108 条：107 通过 / 1 失败 / 0 JS errors**；`dictWords=26202`；耗时约 46 s | 唯一失败：`订阅源: 单源预算为 10 秒`（测试断言 `Feed.budget.direct===7500`，源码 `DIRECT_BUDGET=5500`，见下） |
| 前端功能断言（真实网络 `?real=1`） | 需 server `/proxy` | ❌ 未运行 | 仓库缺 `server.py`；沙箱网络不代表境内实测 |
| 真机/模拟器测试（OCR/TTS/相机） | — | ❌ 无 | Phase 0 环境无 Android 设备 |
| `tools/verify_apk.ps1` | — | ❌ 未运行（无 PowerShell） | 已用 Python/zipfile + aapt2 做等价核对（§2） |

### 关于那 1 条失败断言

`test/test-runner.js:1621-1626` 期望 `Feed.budget.source === 10000 && Feed.budget.direct === 7500`；`feed.js:36-37` 已改为 `SOURCE_BUDGET=10000`、`DIRECT_BUDGET=5500`（注释解释：「直连现在只给 5 秒而不是 7.5 秒……留给直连被 WAF 拦、必须换浏览器引擎重试的路」）。**测试未跟随源码更新**（两个文件同在首个提交 `3da17b9` 引入）。处理建议：Phase 1 开工前把断言改成 5500 并在测试注释写明配对关系，或保留 `>=` 判断。

## 4. 仓库缺失的测试驱动（重要发现）

README §5 与目录树写了 `test/run.sh`（一键三模式）、`test/server.py`（本地站点 + `/proxy`）、`test/cdp.js`（极简 CDP 驱动），但：

- `git ls-tree -r HEAD -- test` 只有 8 个文件：`test/test-runner.js`、`test/site/{bridge-contract-test.js, bridge-contract.html, css, index.html, mock-native.js, shot.html, test-runner.js}`；**`run.sh` / `server.py` / `cdp.js` 从提交历史中就不存在**（只有 3 个提交，首个提交即如此）。
- `test/site/` 缺 `js/`、`css/app.css`、`data/` 资源：`test/site/css` 是 **0 字节普通文件**（mode 100644，推测是 Windows 下软链未被提交）；`test/site/index.html` 明显是旧版（无 `diag.js`/`translate.js`/`boot-box`/`isSystemDark`，却多引用 `test-runner.js`）；`bridge-contract.html` 引用的 `js/util.js` 等在 `test/site/` 下也不存在。
- 结论：**发布快照不能原样跑 `test/run.sh`；`test-runner.js` 靠手工/临时站点才能跑**。

### 本次的临时复现方式（在 `/tmp/lexue-test`，不改仓库、不提交）

1. `cp -r app/assets/www/. /tmp/lexue-test/site/`；复制 `test/test-runner.js` 与 `test/site/{mock-native.js,bridge-contract.html,bridge-contract-test.js}` 进入；`ln -s app/assets/data /tmp/lexue-test/site/data`；在副本 `index.html` 的 `</body>` 前插 `<script src="test-runner.js"></script>`。
2. `python3 -m http.server 8901 --bind 127.0.0.1` 起本地静态服务。
3. `node cdp-run.js http://127.0.0.1:8901/index.html out.json 240000`：launch `chromium --headless=new --no-sandbox --remote-debugging-port=<随机>`，经 CDP（Node 22 内置 WebSocket）新开页面，轮询 `#TESTOUT` 的 `@@RESULT@@{…}` 直到出现或超时。
4. 同法跑 `bridge-contract.html`。

临时环境路径：`/tmp/lexue-test/`（`cdp-run.js`、`func-result.json`、`bridge-result.json`、`http.log`）；**未复制进仓库**。

## 5. 基线结论（Phase 0 出口条件对照）

| 出口条件 | 状态 |
|---|---|
| 仓库、分支、提交、远端明确并记录 | ✅ §顶部 + 下方表格 |
| 能复现原构建 | ✅ 自备 JDK17 + build-tools 34 + platform 34 后 `bash build.sh` 成功，APK SHA-256 已记录 |
| 能跑现有测试并留结果 | ✅ 5 个测试可跑（4 全绿 + 1 测试资产过时）；浏览器测试需重建驱动（§4） |
| 未修改旧功能、未提交 APK/私钥 | ✅ 仅新增 `docs/audit/*`；APK 与审计 keystore 均在 gitignore/仓库外 |
| 关键缺口登记 | 见 `MIGRATION_RISKS.md`：测试驱动缺失、1 条过时断言、真机 OCR/TTS 未验、真实网络未验、许可文本未入包 |

### 复现所需的最小环境变量清单

```
ANDROID_HOME=/home/user/.devtools/android-sdk
JAVA_HOME=/home/user/.devtools/jdk-17.0.21.1+2
WP_KEYSTORE_PASS / WP_KEYSTORE_ALIAS / WP_KEYSTORE_PATH（仓库外）
PATH 前置 $JAVA_HOME/bin
```

> 备注：`build.sh` 的 keystore 提示语固定打印「生成签名密钥 keystore.jks」，实际路径取 `WP_KEYSTORE_PATH`；不要把它与正式发布签名混淆。