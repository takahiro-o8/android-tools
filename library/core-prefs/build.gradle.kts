plugins {
    id("com.android.library")
}

android {
    namespace = "app.simple.core.prefs"
    publishing { singleVariant("release") { withSourcesJar() } }
    testOptions.unitTests.isReturnDefaultValues = true
}

dependencies {
    api("androidx.datastore:datastore-preferences:1.3.0")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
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
