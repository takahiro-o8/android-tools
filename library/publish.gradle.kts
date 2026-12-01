// 各モジュール共通の公開設定。公開先は環境変数 MAVEN_REPO_DIR のフォルダ（CIが maven ブランチへ載せる）。
import java.util.Properties

val libraryVersion = Properties().apply { rootProject.file("version.properties").inputStream().use { load(it) } }
    .getProperty("LIBRARY_VERSION").trim()

apply(plugin = "maven-publish")

afterEvaluate {
    extensions.configure<PublishingExtension> {
        publications {
            create<MavenPublication>("release") {
                from(components["release"])
                groupId = "app.simple"
                artifactId = project.name
                version = libraryVersion
            }
        }
        repositories {
            maven {
                name = "local"
                url = uri(System.getenv("MAVEN_REPO_DIR") ?: rootProject.layout.buildDirectory.dir("repo").get().asFile.path)
            }
        }
    }
}
