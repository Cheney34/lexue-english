// LeXue 顶层构建脚本（Phase 1 起新增，与旧 build.sh 双轨并存）
// 版本、依赖统一在 gradle/libs.versions.toml 维护；实际值记录在 docs/adr/phase-1-build.md
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
