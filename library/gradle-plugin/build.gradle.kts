// 全アプリ共通のビルド設定（Gradleプラグイン app.simple.android-app）。docs/BUILD.md「共通Gradleプラグイン」。
import java.util.Properties

plugins {
    `java-gradle-plugin`
    `maven-publish`
    id("org.jetbrains.kotlin.jvm")
}

val sdk = Properties().apply { rootProject.file("../android-sdk.properties").inputStream().use { load(it) } }
group = "app.simple"
version = Properties().apply { rootProject.file("version.properties").inputStream().use { load(it) } }
    .getProperty("LIBRARY_VERSION").trim()

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

// android-sdk.properties の値と共通Kotlin版をプラグインに埋め込む（アプリ側に版を書かない）。
val sdkValues = sdk.stringPropertyNames().associateWith { sdk.getProperty(it).trim() }.toSortedMap()
val kotlinVersion = Regex("""id\("org\.jetbrains\.kotlin\.jvm"\)\s+version\s+"([^"]+)"""")
    .find(rootProject.file("build.gradle.kts").readText())
    ?.groupValues?.get(1)
    ?: error("library/build.gradle.kts から Kotlin 版を読み取れません")
val generateSdk = tasks.register("generateSdk") {
    val out = layout.buildDirectory.dir("generated/sdk")
    inputs.property("sdk", sdkValues)
    inputs.property("kotlinVersion", kotlinVersion)
    outputs.dir(out)
    doLast {
        val text = buildString {
            appendLine("package app.simple.gradle")
            appendLine()
            appendLine("/** android-sdk.properties 等から生成（編集しない）。 */")
            appendLine("internal object Sdk {")
            appendLine("    const val COMPILE = ${sdkValues.getValue("COMPILE_SDK")}")
            appendLine("    const val COMPILE_MINOR = ${sdkValues.getValue("COMPILE_SDK_MINOR")}")
            appendLine("    const val TARGET = ${sdkValues.getValue("TARGET_SDK")}")
            appendLine("    const val MIN = ${sdkValues.getValue("MIN_SDK")}")
            appendLine("    const val JDK = \"${sdkValues.getValue("JDK")}\"")
            appendLine("    const val BUILD_TOOLS = \"${sdkValues.getValue("BUILD_TOOLS")}\"")
            appendLine("    const val KOTLIN = \"$kotlinVersion\"")
            appendLine("}")
        }
        val dir = out.get().asFile.resolve("app/simple/gradle")
        dir.mkdirs()
        dir.resolve("Sdk.kt").writeText(text)
    }
}
kotlin.sourceSets.named("main") { kotlin.srcDir(generateSdk) }

dependencies {
    compileOnly("com.android.tools.build:gradle:9.5.3")
    testImplementation("junit:junit:4.13.2")
}

gradlePlugin {
    plugins {
        create("androidApp") {
            id = "app.simple.android-app"
            implementationClass = "app.simple.gradle.AndroidAppPlugin"
        }
    }
}

publishing {
    repositories {
        maven {
            name = "local"
            url = uri(System.getenv("MAVEN_REPO_DIR") ?: rootProject.layout.buildDirectory.dir("repo").get().asFile.path)
        }
    }
}
