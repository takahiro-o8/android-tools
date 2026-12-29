plugins {
    id("com.android.library") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.21" apply false
    id("org.jetbrains.kotlin.jvm") version "2.4.21" apply false
}

// 共通部品のSDK・JDKの版はリポジトリ直下の android-sdk.properties（全アプリと同じ値）。
extra["sdk"] = java.util.Properties().apply { rootProject.file("../android-sdk.properties").inputStream().use { load(it) } }
