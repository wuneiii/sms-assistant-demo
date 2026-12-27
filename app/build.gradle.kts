plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// 敏感配置（如 DeepSeek API Key）只从构建环境变量读取，不写入 local.properties、gradle.properties 或源码。
// Windows PowerShell 示例：$env:DEEPSEEK_API_KEY = "sk-..."，然后重新同步 Gradle / 构建。
fun environmentValue(name: String, defaultValue: String = ""): String =
    providers.environmentVariable(name).orNull?.trim()?.takeIf { it.isNotEmpty() } ?: defaultValue

fun String.asBuildConfigString(): String =
    "\"" + replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "") + "\""

val deepSeekApiKey = environmentValue("DEEPSEEK_API_KEY")
val deepSeekApiUrl = environmentValue(
    "DEEPSEEK_API_URL",
    "https://api.deepseek.com/chat/completions",
)
val deepSeekModel = environmentValue("DEEPSEEK_MODEL", "deepseek-chat")

android {
    namespace = "com.tiris.apsms.demo"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.tiris.apsms.demo"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "DEEPSEEK_API_KEY", deepSeekApiKey.asBuildConfigString())
        buildConfigField("String", "DEEPSEEK_API_URL", deepSeekApiUrl.asBuildConfigString())
        buildConfigField("String", "DEEPSEEK_MODEL", deepSeekModel.asBuildConfigString())
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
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
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}