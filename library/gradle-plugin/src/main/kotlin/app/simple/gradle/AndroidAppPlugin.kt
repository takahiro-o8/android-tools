package app.simple.gradle

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import java.io.File
import java.util.Properties

/**
 * 全アプリ共通のビルド設定。`com.android.application` の後に `id("app.simple.android-app")` を書くと：
 * - SDK・JDKの版（android-tools の android-sdk.properties。アプリ側には書かない）
 * - 版数：CI（`CI_VERSION_CODE`・`CI_VERSION_NAME`）があればそれ、無ければ version.properties
 * - 配布版の署名：ルートの keystore.properties（CIがSecretsから作る。Gitに入れない）。無ければデバッグ鍵（手元の確認用。CIは証明書を照合するので公開されない）
 * - 配布版はR8で縮小（proguard-android-optimize.txt と、あれば proguard-rules.pro）
 * - 配布APKの軽量化：対象ABIを arm64-v8a に限定し、jniLibs と dex を APK 内で圧縮（useLegacyPackaging = true）、言語リソースを ja/en に限定、未使用の BouncyCastle PQC テーブルを除外
 * - Compose、単体テストでのリソース利用と失敗時の詳しい表示
 * アプリの `android { }` に書いた値はこれより優先される。
 */
class AndroidAppPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.pluginManager.withPlugin("com.android.application") { configure(project) }
    }

    private fun configure(project: Project) {
        val root = project.rootProject.projectDir
        val base = readProperties(File(root, "version.properties"))
        val signing = File(root, "keystore.properties").takeIf { it.isFile }?.let(::readProperties)
        val env = project.providers
        val java = JavaVersion.toVersion(Sdk.JDK)

        val android = project.extensions.getByType(ApplicationExtension::class.java)
        android.compileSdk { version = release(Sdk.COMPILE) { minorApiLevel = Sdk.COMPILE_MINOR } }
        android.buildToolsVersion = Sdk.BUILD_TOOLS
        android.defaultConfig.apply {
            minSdk = Sdk.MIN
            targetSdk = Sdk.TARGET
            versionCode = env.environmentVariable("CI_VERSION_CODE").orNull?.trim()?.toInt()
                ?: base.required("VERSION_CODE").toInt()
            versionName = env.environmentVariable("CI_VERSION_NAME").orNull?.trim()
                ?: base.required("VERSION_NAME")
            ndk {
                abiFilters += SUPPORTED_ABIS
            }
        }
        android.androidResources.apply {
            localeFilters += SUPPORTED_LOCALES
        }
        android.packaging.apply {
            jniLibs.useLegacyPackaging = true
            jniLibs.excludes += EXCLUDED_ABI_PATTERNS
            dex.useLegacyPackaging = true
            resources.excludes += EXCLUDED_RESOURCE_PATTERNS
        }
        android.compileOptions.apply {
            sourceCompatibility = java
            targetCompatibility = java
        }
        android.buildFeatures.compose = true
        val release = if (signing != null) {
            android.signingConfigs.create("release").apply {
                storeFile = resolveFrom(root, signing.required("storeFile"))
                storePassword = signing.required("storePassword")
                keyAlias = signing.required("keyAlias")
                keyPassword = signing.required("keyPassword")
            }
        } else {
            android.signingConfigs.getByName("debug")
        }
        android.buildTypes.getByName("release").apply {
            isMinifyEnabled = true
            isShrinkResources = true
            val rules = project.file("proguard-rules.pro")
            proguardFiles(*listOfNotNull(android.getDefaultProguardFile("proguard-android-optimize.txt"), rules.takeIf { it.isFile }).toTypedArray())
            signingConfig = release
        }
        android.testOptions.unitTests.isIncludeAndroidResources = true
        val metadataFloor = resolveKotlinFloor(root, Sdk.KOTLIN)
        project.configurations.configureEach { config ->
            config.resolutionStrategy.eachDependency { details ->
                if (details.requested.group == "org.jetbrains.kotlin" &&
                    details.requested.name == "kotlin-metadata-jvm"
                ) {
                    val requested = details.requested.version.orEmpty()
                    if (shouldUpgradeVersion(requested, metadataFloor)) {
                        details.useVersion(metadataFloor)
                        details.because("Hilt/Dagger の kotlin-metadata-jvm を最新の Kotlin 版($metadataFloor)に合わせる")
                    }
                }
            }
        }
        project.tasks.withType(Test::class.java).configureEach { test ->
            test.testLogging { log ->
                log.events("failed")
                log.exceptionFormat = TestExceptionFormat.FULL
                log.showCauses = true
                log.showStackTraces = true
            }
        }
    }
}

internal val SUPPORTED_ABIS = listOf("arm64-v8a")
internal val EXCLUDED_ABI_PATTERNS = setOf("lib/x86/**", "lib/x86_64/**", "lib/armeabi-v7a/**")
internal val SUPPORTED_LOCALES = listOf("ja", "en")
internal val EXCLUDED_RESOURCE_PATTERNS = setOf("org/bouncycastle/pqc/**")

private val KOTLIN_PLUGIN_VERSION_REGEX =
    Regex("""id\("org\.jetbrains\.kotlin\.[^"]+"\)\s+version\s+"([0-9]+(?:\.[0-9]+)*)"""")

internal fun readProperties(file: File): Properties =
    Properties().apply { file.reader(Charsets.UTF_8).use { load(it) } }

internal fun Properties.required(key: String): String =
    getProperty(key)?.trim()?.takeIf { it.isNotEmpty() } ?: error("$key がありません")

/** keystore.properties の storeFile：絶対パス(CIが書く)はそのまま、相対パスはルートから。`File(root, 絶対パス)` はつなげてしまうので使わない。 */
internal fun resolveFrom(root: File, path: String): File = File(path).let { if (it.isAbsolute) it else File(root, path) }

internal fun resolveKotlinFloor(root: File, embeddedKotlin: String): String {
    val buildFile = File(root, "build.gradle.kts")
    val detected = if (buildFile.isFile) {
        KOTLIN_PLUGIN_VERSION_REGEX.findAll(buildFile.readText(Charsets.UTF_8))
            .map { it.groupValues[1] }
            .fold(embeddedKotlin) { best, candidate ->
                if (shouldUpgradeVersion(best, candidate)) candidate else best
            }
    } else {
        embeddedKotlin
    }
    return detected
}

internal fun shouldUpgradeVersion(current: String, target: String): Boolean {
    if (target.isBlank()) return false
    if (current.isBlank()) return true
    val cur = parseNumericVersion(current) ?: return false
    val tgt = parseNumericVersion(target) ?: return false
    val len = maxOf(cur.size, tgt.size)
    for (i in 0 until len) {
        val c = cur.getOrElse(i) { 0 }
        val t = tgt.getOrElse(i) { 0 }
        if (c != t) return c < t
    }
    return false
}

private fun parseNumericVersion(version: String): List<Int>? {
    val core = version.substringBefore('-')
    val parts = core.split('.')
    if (parts.isEmpty() || parts.any { it.isEmpty() || it.any { ch -> !ch.isDigit() } }) return null
    return parts.map { it.toInt() }
}

