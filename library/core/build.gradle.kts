plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.simple.core"
    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
    }
    buildFeatures { compose = true }
    publishing { singleVariant("release") { withSourcesJar() } }
}


dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.11.01")
    api(composeBom)
    api("androidx.compose.material3:material3")
    api("androidx.compose.ui:ui")
    api("androidx.compose.foundation:foundation")
    api("androidx.compose.material:material-icons-core")
    testImplementation("junit:junit:4.13.2")
}

val sdk = rootProject.extra["sdk"] as java.util.Properties
fun sdk(key: String): String = sdk.getProperty(key).trim()
android {
    compileSdk { version = release(sdk("COMPILE_SDK").toInt()) { minorApiLevel = sdk("COMPILE_SDK_MINOR").toInt() } }
    buildToolsVersion = sdk("BUILD_TOOLS")
    defaultConfig { minSdk = sdk("MIN_SDK").toInt() }
    JavaVersion.toVersion(sdk("JDK")).let { compileOptions { sourceCompatibility = it; targetCompatibility = it } }
}

apply(from = rootProject.file("publish.gradle.kts"))
