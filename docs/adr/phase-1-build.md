# Phase 1 构建迁移与 Compose 主壳（2026-12-30）

状态：已实施（2026-12-30 提交并推送到 main）
关联：`docs/adr/phase-0-decisions.md`（D1–D5）、蓝图 `ARCHITECTURE.md` §4、`AGENTS.md` §8

## 1. 结论：双轨构建

| 构建链 | 入口 | 作用 | 现状 |
|---|---|---|---|
| 旧链（基线） | `bash build.sh` | 复现 v1.3.1 基线，保留作回退 | 可用；已按 D1 把 minSdk 改为 26 |
| 新链（Phase 1 起） | `./gradlew :app:assembleDebug` | Kotlin + Compose 主壳，旧 Java / WebView 原样共存 | 可用；本地构建 + 单测通过 |

## 2. 版本记录（AGENTS §8）

| 组件 | 版本 | 说明 |
|---|---|---|
| JDK | Temurin 17.0.21.1+2 | 本地 `/home/user/.devtools/jdk-17.0.21.1+2`；Gradle 9 / AGP 9 要求 JDK 17+ |
| Gradle | 9.9.4（wrapper） | `gradle/wrapper/gradle-wrapper.properties` |
| AGP | 9.5.3 | **AGP 9 内置 Kotlin**：不能再应用 `org.jetbrains.kotlin.android`（会直接报错），`kotlin {}` 扩展仍可用（用于设 jvmTarget） |
| Kotlin（AGP 内置） | 2.2.10 | 与 AGP 9.5.3 依赖的 kotlin-gradle-plugin 版本一致 |
| Compose 编译器插件 | `org.jetbrains.kotlin.plugin.compose` 2.2.10 | 与内置 Kotlin 对齐 |
| Compose BOM | 2026.12.00（material3 1.5.0、ui 1.13.1） | 见 `gradle/libs.versions.toml` |
| compileSdk | 37 + `compileSdkMinor = 2`（android-37.2） | Compose ui 1.13.1 要求 compileSdk ≥ 37.1 |
| targetSdk | 34（不变） | Phase 1 不动 |
| minSdk | 26（D1） | Android 8.0 |
| Android SDK | cmdline-tools 24.0；platform-tools 37.0.3；build-tools 34.0.0 / 36.0.0 / 36.1.0 / 37.0.0；platforms android-34 / 36 / 36.1 / 37.0 / 37.1 / 37.2 | 本地 `/home/user/.devtools/android-sdk`（1.7 GB） |
| 依赖 | core-ktx 1.20.0、activity-compose 1.13.1、lifecycle-runtime-compose / lifecycle-viewmodel-compose 2.11.1、navigation-compose 2.10.2、datastore-preferences 1.3.0、material-icons-core（BOM 1.7.8） | `gradle/libs.versions.toml` |
| 未新增 | Room / Retrofit / Ktor / Hilt / material-icons-extended | P2+ 再引入 |

## 3. 文件变更

新增（Gradle 链）：
- `settings.gradle.kts`、`build.gradle.kts`、`gradle.properties`、`gradle/libs.versions.toml`、`gradlew`、`gradlew.bat`、`gradle/wrapper/*`
- `app/build.gradle.kts`
  - 复用上游目录：`java/`（旧 Java 壳）、`res/`、`assets/`；`jniLibs` 指向 `prebuilt/lib`；另加 `libs/tesseract4android.jar`（与 build.sh 同一个 jar，不升级）
  - 版本号读取根 `version.json`（与 build.sh 同一来源；Phase 1 仍为 1.3.1 / versionCode 10，发版再按 D4 改 2.0.0 / 11）
  - 签名：只从环境变量 `WP_KEYSTORE_PATH / WP_KEYSTORE_PASS / WP_KEYSTORE_ALIAS` 读取，不写入仓库；未设置时 release 为未签名 APK，debug 用 debug keystore
  - `packaging.jniLibs.useLegacyPackaging = true`（对应清单 `extractNativeLibs="true"`，与旧 APK 打包方式一致）
- `app/src/main/AndroidManifest.xml`：Gradle 专用清单（无 `package` 属性，AGP 8+ 禁止）。**入口 Activity = `.LeXueActivity`（MAIN/LAUNCHER）；`.MainActivity` 改为 `exported=false`、去掉 intent-filter**，由 Compose 壳显式 Intent 拉起。
- `app/src/main/java/com/wordpalace/app/…`（Kotlin）：
  - `LeXueActivity`、`ui/LeXueApp`、`ui/LeXueDestination`、`ui/components/LeXueComponents`
  - `core/design/{Color,Type,Shape,Theme}.kt`：Color / Typography / Shape / Spacing / Elevation / Motion token
  - `core/datastore/{ThemeMode,ThemePreferences}.kt`：DataStore Preferences 持久化主题
  - `feature/home/HomeScreen`、`feature/study/StudyScreen`、`feature/knowledge/KnowledgeScreen`、`feature/settings/SettingsScreen`、`feature/legacy/LegacyLauncher`
- `app/src/test/java/…`：`ThemeModeTest`（3 条）、`LeXueDestinationTest`（2 条）

修改（旧链，仅 ADR 已批准的项）：
- `build.sh`：`--min-sdk-version 21 → 26`（aapt2 link / apksigner sign / verify）、`d8 --min-api 21 → 26`（D1）
- `app/AndroidManifest.xml`：`<uses-sdk minSdkVersion 21 → 26`（D1；实测 aapt2 以清单里的 uses-sdk 为准，只改命令行参数不生效）
- 未改任何 Java / JS / assets / 词库 / OCR 模型

## 4. 双构建说明

### 旧链（基线）
```bash
export ANDROID_HOME=…/android-sdk JAVA_HOME=…/jdk-17.0.21.1+2
export WP_KEYSTORE_PASS=… WP_KEYSTORE_ALIAS=… WP_KEYSTORE_PATH=…/wp-audit.jks   # 审计临时密钥，不是发布密钥
bash build.sh
```
2026-12-30 实测：成功；`sdkVersion:'26'`、`targetSdkVersion:'34'`；APK 9,129,175 字节，SHA-256 `644592f4e191e0aa7d8cbf09a3d83049a1055a2be75e513bf81b521054b166ab`（minSdk 变更后与 Phase 0 基线 `d9cf8885…` 不同属预期；v2+v3 签名校验通过，v1 因 minSdk≥24 不再需要）。

### 新链（Gradle）
```bash
export ANDROID_HOME=…/android-sdk JAVA_HOME=…/jdk-17.0.21.1+2
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```
2026-12-30 实测：
- `:app:assembleDebug` BUILD SUCCESSFUL → `app/build/outputs/apk/debug/app-debug.apk`（约 24.1 MB，debug 签名，未开 R8，12 个 dex；未开 R8 时每次打包体积有约 1 万字节的浮动）
  - package `com.wordpalace.app`、versionCode 10 / versionName 1.3.1；minSdk 26 / targetSdk 34 / compileSdk 37（37.2）
  - launchable-activity = `com.wordpalace.app.LeXueActivity`；`MainActivity` 仍在且 `exported=false`
  - native-code：`arm64-v8a`、`armeabi-v7a`（另有 androidx 自带的 x86 / x86_64 小库）
  - 权限：INTERNET、ACCESS_NETWORK_STATE（另有 AndroidX 自动生成的 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`）
- `:app:testDebugUnitTest` BUILD SUCCESSFUL：5 tests / 0 failures（ThemeModeTest 3、LeXueDestinationTest 2）

注意：
- 仓库内不存 SDK 路径：用 `ANDROID_HOME` 环境变量，或本机 `local.properties`（已 gitignore）。
- 仓库里的 `gradlew` 已标记为可执行（100755）；Windows 克隆时若权限位丢失，用 `bash gradlew …` / `sh gradlew …`（Git Bash）或 `gradlew.bat` 即可。
- 首次构建需联网拉 Gradle 发行版与 maven 依赖（google() + mavenCentral()）。
- 本沙箱的 Gradle daemon 被沙箱负载强杀后会在 `.gradle/`、`~/.gradle/caches/` 留下 `.lock`，删除 lock 后重试即可（环境问题，与仓库无关）。
- 本沙箱的 JDK 需要系统 CA（出口网关 CA）才能访问 Google Maven：已把 `/etc/ssl/certs/ca-certificates.crt` 导入 JDK 的 `cacerts`（本机环境操作，不涉及仓库）。

## 5. 双清单取舍
- AGP 8+ 禁止源清单带 `package` 属性 → Gradle 用 `app/src/main/AndroidManifest.xml`（namespace 由 Gradle 指定）。
- 旧 build.sh 的 aapt2 link 依赖源清单里的 `package` 属性 → 保留 `app/AndroidManifest.xml`（仅改 minSdk）。
- 两条链并存期间：`app/AndroidManifest.xml` 是 build.sh 专用的上游快照，`app/src/main/AndroidManifest.xml` 是新链清单；除「入口 Activity」「package 属性」「uses-sdk」外两者需保持同步。build.sh 退役（预计 Phase 6 前后）后删除旧清单。

## 6. Phase 1 清单对照
- [x] 评估自定义构建链迁移 Gradle 的风险（本文档 §1–§5）
- [x] 保留 Legacy WebView route：`MainActivity` 原封不动；Compose 壳首页/学习/我的用显式 Intent 进入，返回键回壳
- [x] Kotlin + Compose 主框架：`LeXueActivity` + `LeXueApp`（NavigationBar 四栏：首页 / 学习 / 知识库 / 我的）
- [x] 统一导航与主题：Navigation Compose + `LeXueTheme`（Light/Dark/System + Android 12+ 动态取色，品牌色 `#3D5A80` 回退；DataStore 持久化，可在「我的 → 外观」切换）
- [x] 新首页 Dashboard：今日学习计划 / 今日待复习 / 快捷入口 / 最近学习记录 —— 全部**明确空状态**（未迁 IndexedDB，不显示虚构统计）
- [x] 无设备 UI 验证：`android preview list/render --build-working-dir app` 渲染 6 个 `@Preview`（Home 浅/深、Study 浅、Knowledge 浅、Settings 浅/深），逐张目检布局、文案、浅/深色对比正常
  - 渲染工具：Android CLI `cmdline-tools/latest/bin/android preview render --fqn com.wordpalace.app.ui.preview.LeXuePreviewsKt.<名称> -o <目录>`（首次会下载约 284 MB preview pack）
  - 目检发现的首个问题及修复：`ElevatedCard` 卡片底色偏紫（M3 baseline 的 `surfaceContainer*` 未覆盖）→ 在 `Color.kt` 的 `lightColorScheme` / `darkColorScheme` 中显式覆盖 `surfaceContainerLowest/Low/Container/High/Highest`、`surfaceTint`、`inverseSurface`、`inverseOnSurface` 为品牌蓝灰（浅色 #FFFFFF / #F2F6FB / #EDF2F8 / #E7EDF4 / #E1E8F0，深色 #171F28 / #1B232D / #252E38 / #303943），重渲染确认卡片已转为蓝灰
- [ ] 测试 Compose 与 Legacy 页面来回导航：**无真机/模拟器**，交互（点击进旧版、返回键、主题切换写盘、动态取色）未做运行时验证，仅静态渲染预览 + 编译 + 单测

## 7. 已知缺口 / 待确认
1. 真机验证（2026-12-30，Xiaomi 17 / HyperOS 4.0 API 37，adb）：用发布密钥（与手机上已装 1.3.1 同一证书 SHA-256 `37e9d3db…f8db`）签名的 release APK 经 `adb install -r` 覆盖安装成功（firstInstallTime 不变、数据保留）；冷启动 `LeXueActivity` 正常，Compose 首页与系统深色/动态取色渲染正常，无崩溃；系统「应用信息」页显示新图标（书页 + 星火自适应图标，经 MIUI 圆角遮罩）与「乐学」。`MainActivity` 为 `exported=false` 已由 `adb shell am start -n com.wordpalace.app/.MainActivity` 被拒（SecurityException）反向确认。**未验证**：点击交互（Compose↔Legacy 跳转、主题切换写盘、动态取色开关）——MIUI 默认禁止 adb 注入输入事件（需开「USB 调试（安全设置）」），留给机主手动验收。
2. 应用名 / 图标（2026-12-30 已按确认改名）：`version.json` 与 `app/assets/www/version.json` 的 `appName`、`app/res/values/strings.xml` 的 `app_name` 均改为「乐学」；新增自适应图标 `app/res/mipmap-anydpi-v26/ic_launcher.xml`（background = `drawable/ic_launcher_background.xml` 品牌蓝竖向渐变；foreground = `drawable/ic_launcher_foreground.xml`，翻开的书 + 金色四角星火，主体收在 66dp 安全区内；monochrome 复用 foreground）。minSdk 26 起自适应图标全量生效；`tools/make_icon.py` 同步改成同一套矢量几何（书页 + 星火 + 同一渐变），重生成 `mipmap-*dpi/ic_launcher.png`（48/72/96/144/192）作资源兜底；`test/test-runner.js` 与 `test/site/test-runner.js` 的 appName 断言同步改为「乐学」。旧版 WebView 页面内文案（`index.html` 标题栏「乐学英语」等）未动，留待 P5 旧模块原生化时统一。
3. 版本号：Gradle 同样读 `version.json`（1.3.1 / 10）；D4 的 2.0.0 / 11 在首个 2.0 发布前修改（届时 build.sh 版本一起变）。
4. debug APK 24 MB、12 个 dex（未混淆）；release 需开 R8（Phase 6）。
5. `gradle-wrapper.jar`（49,154 字节，SHA-256 `621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8`）是二进制，**未入库**（根目录 `.gitignore` 已忽略）：`gradlew` / `gradlew.bat` 开头加了 bootstrap，首次运行若发现缺失就从 `https://raw.githubusercontent.com/gradle/gradle/v9.9.4/gradle/wrapper/gradle-wrapper.jar` 下载并做 SHA-256 校验（已实测：移走 jar 后 `./gradlew --version` 自动补回并通过校验，与官方 Gradle 9.9.4 仓库内文件逐字节一致）。首次运行需联网。