plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

// 이 저장소는 Nextcloud 동기화 폴더 안에 있다. Nextcloud가 build/ 산출물을 가상 파일(reparse point)로
// 바꾸면 Gradle이 snapshot을 못 떠서 빌드가 깨지므로, 빌드 출력은 동기화 밖(%LOCALAPPDATA%\mupl-build)에 둔다.
val externalBuildRoot: File? = System.getenv("LOCALAPPDATA")?.let { File(it, "mupl-build") }
if (externalBuildRoot != null) {
    allprojects {
        layout.buildDirectory.set(File(externalBuildRoot, if (this == rootProject) "root" else name))
    }
}
