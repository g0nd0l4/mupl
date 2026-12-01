plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

// Build output goes outside the source tree (%LOCALAPPDATA%\mupl-build on Windows). When the checkout sits
// in a cloud-synced folder, the sync client can turn build/ outputs into placeholder files (reparse points)
// that Gradle cannot snapshot, which breaks the build.
val externalBuildRoot: File? = System.getenv("LOCALAPPDATA")?.let { File(it, "mupl-build") }
if (externalBuildRoot != null) {
    allprojects {
        layout.buildDirectory.set(File(externalBuildRoot, if (this == rootProject) "root" else name))
    }
}
