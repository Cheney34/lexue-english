# docs/audit — Phase 0 审计索引

快照：`Cheney34/lexue-english` `main` @ `92b2353`（v1.3.1）。审计日期：2026-12-30。

| 文件 | 内容 |
|---|---|
| `BUILD_BASELINE.md` | 构建与测试基线（环境、命令、APK 元数据与 SHA-256、5 套测试结果、缺失的测试驱动） |
| `LICENSING_REPORT.md` | 许可与合规审计（MIT/ECDICT/Tesseract 等、APK 无许可文本的缺口、重制新增依赖预检） |
| `FEATURE_MATRIX.md` | 全功能矩阵（入口/实现/数据/现有验证/迁移波次）＋ 用户大纲中蓝图未覆盖的新增项 |
| `DATA_SCHEMA.md` | IndexedDB `wordpalace` v1 五个 store、`wp.settings`、6 个 meta 键、只读资产结构、现有备份缺口 |
| `BRIDGE_INVENTORY.md` | JS⇄原生 18 个 `@JavascriptInterface` 方法、超时配对、隐藏 WebView 通道、WebView 安全边界 |
| `MIGRATION_RISKS.md` | 18 项风险登记 + 需新增的 5 个 ADR |
| `build_baseline.log` | 2026-12-30 的 `bash build.sh` 完整日志（41 行） |

决策记录见 `docs/adr/phase-0-decisions.md`。