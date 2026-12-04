plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.simple.core.widget"
    buildFeatures { compose = true }
    publishing { singleVariant("release") { withSourcesJar() } }
}


dependencies {
    api("androidx.glance:glance-appwidget:1.2.0")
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
