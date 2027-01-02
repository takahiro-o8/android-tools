package app.simple.gradle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AndroidAppPluginTest {
    private val root = File("/work/app")

    @Test fun absoluteStoreFileIsKept() {
        // CI は RUNNER_TEMP の絶対パスを書く(1.3.0 はルートとつなげてしまい、CIの署名が失敗した)
        assertEquals(File("/home/runner/work/_temp/production-keystore"), resolveFrom(root, "/home/runner/work/_temp/production-keystore"))
    }

    @Test fun relativeStoreFileIsFromTheRoot() {
        assertEquals(File(root, "release.jks"), resolveFrom(root, "release.jks"))
    }

    @Test fun propertiesAreReadAsUtf8AndRequiredKeysChecked() {
        val f = Files.createTempFile("keystore", ".properties").toFile()
        try {
            f.writeText("storePassword=パス word\\=1\nkeyAlias= app \n", Charsets.UTF_8)
            val p = readProperties(f)
            assertEquals("パス word=1", p.required("storePassword"))
            assertEquals("app", p.required("keyAlias"))
            assertThrows(IllegalStateException::class.java) { p.required("keyPassword") }
        } finally {
            f.delete()
        }
    }

    @Test fun arm64OnlyAbiFilterDoesNotConflictWithExcludes() {
        assertEquals(listOf("arm64-v8a"), SUPPORTED_ABIS)
        assertEquals(
            setOf("lib/x86/**", "lib/x86_64/**", "lib/armeabi-v7a/**"),
            EXCLUDED_ABI_PATTERNS,
        )
        assertEquals(false, EXCLUDED_ABI_PATTERNS.any { it.contains("arm64-v8a") })
    }

    @Test fun localeAndResourceExcludesMatchCommonPolicy() {
        assertEquals(listOf("ja", "en"), SUPPORTED_LOCALES)
        assertEquals(setOf("org/bouncycastle/pqc/**"), EXCLUDED_RESOURCE_PATTERNS)
    }

    @Test fun sdkMinimumTargetsAndroid17OrNewer() {
        assertEquals(true, Sdk.MIN >= 37)
        assertEquals(Sdk.TARGET, Sdk.MIN)
        assertEquals(Sdk.COMPILE, Sdk.TARGET)
    }

    @Test fun kotlinMetadataFloorPrefersNewerVersionWithoutDowngrading() {
        assertEquals(true, shouldUpgradeVersion("2.3.21", "2.5.0"))
        assertEquals(false, shouldUpgradeVersion("2.5.0", "2.5.0"))
        assertEquals(false, shouldUpgradeVersion("2.6.0", "2.5.0"))
        assertEquals(true, shouldUpgradeVersion("", "2.5.0"))

        val dir = Files.createTempDirectory("gradle-plugin-kotlin").toFile()
        try {
            File(dir, "build.gradle.kts").writeText(
                """
                plugins {
                    id("org.jetbrains.kotlin.plugin.compose") version "2.6.1" apply false
                }
                """.trimIndent(),
                Charsets.UTF_8,
            )
            assertEquals("2.6.1", resolveKotlinFloor(dir, "2.5.0"))
            assertEquals("2.7.0", resolveKotlinFloor(dir, "2.7.0"))
        } finally {
            dir.deleteRecursively()
        }
    }
}
