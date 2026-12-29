plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "app.simple.core.updater"
    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
    }
    buildFeatures { compose = true }
    publishing { singleVariant("release") { withSourcesJar() } }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    api(project(":core"))
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("androidx.datastore:datastore-preferences:1.3.0")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver3:5.5.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.work:work-testing:2.12.0")
    testImplementation("androidx.test:core:1.7.0")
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
