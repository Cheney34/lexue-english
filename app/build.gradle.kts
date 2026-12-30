import groovy.json.JsonSlurper
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// LeXue app 模块（Phase 1 新增）
// - 复用上游目录：java/（旧 Java 壳）、res/、assets/、src/main/AndroidManifest.xml（Gradle 专用清单）
// - 新 Kotlin/Compose 代码放 src/main/java/（与 libs.versions.toml 中依赖一起演进）
// - 旧 build.sh 仍是独立可复现的基线构建，不读取本文件

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// 版本号唯一来源：仓库根 version.json（与 build.sh 一致；发版时按 ADR D4 改为 2.0.0 / 11）
val versionJsonFile: File = rootProject.file("version.json")
@Suppress("UNCHECKED_CAST")
val versionJson: Map<String, Any?> = JsonSlurper().parse(versionJsonFile) as Map<String, Any?>
val appVersionName: String = versionJson["versionName"] as? String ?: "1.0.0"
val appVersionCode: Int = (versionJson["versionCode"] as? Number)?.toInt() ?: 1

// 发布签名：沿用作者本地的发布密钥，只从环境变量读取，绝不写入仓库（AGENTS §8 / D4）
val releaseStorePath: String? = System.getenv("WP_KEYSTORE_PATH")
val releaseStorePass: String? = System.getenv("WP_KEYSTORE_PASS")
val releaseKeyAlias: String? = System.getenv("WP_KEYSTORE_ALIAS")
val hasReleaseKeystore: Boolean =
    !releaseStorePath.isNullOrBlank() && !releaseStorePass.isNullOrBlank() && !releaseKeyAlias.isNullOrBlank()

android {
    namespace = "com.wordpalace.app"
    // Compose BOM 2026.12.00 的 ui 1.13.1 要求 compileSdk ≥ 37.1；本机已装 android-37.2
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.wordpalace.app"
        minSdk = 26          // ADR D1：21 → 26（Android 8.0）
        targetSdk = 34       // Phase 1 保持与上游一致
        versionCode = appVersionCode
        versionName = appVersionName
        // 2.2：Vosk 离线语音库自带 4 个 ABI 的 .so，仅保留 arm64-v8a（Xiaomi 17 / 主流新机），控制包体积
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = file(releaseStorePath!!)
                storePassword = releaseStorePass
                keyAlias = releaseKeyAlias
                keyPassword = releaseStorePass
            }
        }
    }

    buildTypes {
        debug {
            // 包名与正式版一致，方便覆盖安装验证
        }
        release {
            isMinifyEnabled = false
            if (hasReleaseKeystore) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // 显式用 this.sourceSets：Kotlin DSL 里裸写 sourceSets 会被 Project 的 Java 插件扩展遮蔽
    this.sourceSets.getByName("main").apply {
        // Gradle 专用清单（不含 package 属性；namespace 由上面指定）
        manifest.srcFile("src/main/AndroidManifest.xml")
        // 旧 Java 壳（java/）与新增 Kotlin（src/main/java/）并存；directories 是 AGP 9 的推荐写法（srcDirs 已弃用）
        java.directories.add("java")
        kotlin.directories.add("src/main/java")
        res.directories.add("res")
        assets.directories.add("assets")
        // 上游自带的两 ABI Tesseract 原生库（旧 build.sh 手工 zip 进 APK，Gradle 走 jniLibs）
        jniLibs.directories.add(rootProject.file("prebuilt/lib").path)
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            // 与旧 APK 一致：对应清单 android:extractNativeLibs="true"
            useLegacyPackaging = true
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    // 2.3：模型资源大（~150MB），VM 4GB 内存下 lintVital 会 OOM，发布构建跳过 lintVital
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)

    // 上游离线 OCR：与 build.sh 的 JAVA_LIBS 同一个 jar（只做编译与打包，不升级）
    implementation(files(rootProject.file("libs/tesseract4android.jar")))

    // 2.2：离线语音识别（Vosk）；模型打包在 assets/model-en-us（vosk-model-small-en-us-0.15）
    // JNA 必须用 @aar 并排除 vosk 自带的传递依赖：Gradle 同时解析到 aar 与 jar 两个变体会导致重复类
    implementation(libs.vosk.android) {
        exclude(group = "net.java.dev.jna", module = "jna")
    }
    implementation("net.java.dev.jna:jna:5.13.0@aar")

    // 2.3：离线自然语音合成（sherpa-onnx v1.13.8，本地 AAR；模型 assets/tts-model-en-us，Piper amy medium）
    implementation(files(rootProject.file("libs/sherpa-onnx-1.13.8.aar")))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
