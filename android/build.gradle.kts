plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
}

// Redirect build outputs outside OneDrive desktop sync to prevent file locks during DEX/R8 builds
val externalBuildRoot = File(System.getenv("LOCALAPPDATA") ?: System.getProperty("java.io.tmpdir"), "GeminiCustomAndroidBuild")
subprojects {
    layout.buildDirectory.set(File(externalBuildRoot, project.name))
}
