# Phase 0 决策记录（2026-12-30）

用户确认的结论如下。本文件是 Phase 1 开工依据；与蓝图冲突处以本文件为准。

| 编号 | 事项 | 决定 | 落地动作 |
|---|---|---|---|
| D1 | minSdk | **21 → 26**（Android 8.0） | Phase 1 起 Gradle `minSdk = 26`；`build.sh` 的 `--min-sdk-version` 同步改为 26；README 的「Android 5.0 起」更新。LiquidDock 基础效果可用；完整 AGSL 折射仍需 API 33+，按版本降级 |
| D2 | AI 优先级 | **不提前**，按蓝图放 P4 | Phase 1 不做 AI Provider；现有 `Bridge.http/Net` 不改（2.5s/2s 超时、4MB、无流式，不适合 AI） |
| D3 | 包名 applicationId | **不改**，保持 `com.wordpalace.app` | 不新增 `com.koufik.lexue`；所有升级路径按覆盖安装设计 |
| D4 | 发版 | 沿用**现有发布签名**；`versionName = 2.0.0`，`versionCode` 从 **11** 起；**删除旧 GitHub Releases**；包名不改 | 删旧 Release 前先备份旧 APK 与 `v1.3.1` tag；发布签名不进仓库（沿用作者本地/CI 保管的那把）；审计临时 keystore（`wp-audit.jks`）不可复用 |
| D5 | Phase 0 审计文档 | **提交并推送**到 `Cheney34/lexue-english` `main` | 本目录 + `docs/audit/*` 一次提交（2026-12-30） |

## 仍未拍板的小项（不阻塞 Phase 1）

1. 数据迁移范围（ADR-001）：`meta.read/star` 建议迁；`meta.feeds` 订阅列表从 `settings.feeds` 重建、缓存重抓；`meta.fulltext/tr` 不迁；`daily` 必迁。→ Phase 2 前确认。
2. `daily.correct` 恒 0 的历史字段：默认 bug-for-bug 保留，不主动「修正」。→ Phase 2 前确认。
3. 桌面小组件、语音转文字/发音评判、LiquidDock 逐按钮应用的具体排期：蓝图未排，等 Phase 1 设计系统定稿后再定。
4. 旧 `exitApp` 桥方法：JS 未使用，可随新桥清理。

## 基线（不随决策改变）

- 审计快照：`main` @ `92b2353`（v1.3.1，`versionCode 10`，旧 minSdk 21）
- 基线 APK SHA-256：`d9cf8885f9a316e8a6f117403766d772627e1a5994ad397f10f91a0306745e40`（9,129,175 字节，审计签名，仅作构建基线）
- 详见 `docs/audit/BUILD_BASELINE.md` 与 `docs/audit/MIGRATION_RISKS.md`。