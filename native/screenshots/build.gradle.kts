plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose.multiplatform)
    application
}

kotlin {
    jvmToolchain(21)
}

val hostOs = System.getProperty("os.name").lowercase()
val hostArch = System.getProperty("os.arch").lowercase()
val lwjglNatives = when {
    hostOs.contains("mac") && (hostArch.contains("aarch64") || hostArch.contains("arm64")) -> "natives-macos-arm64"
    hostOs.contains("mac") -> "natives-macos"
    hostOs.contains("win") -> "natives-windows"
    else -> "natives-linux"
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.lwjgl.core)
    implementation(libs.lwjgl.egl)
    implementation(libs.lwjgl.opengles)
    runtimeOnly(variantOf(libs.lwjgl.core) { classifier(lwjglNatives) })
    runtimeOnly(variantOf(libs.lwjgl.opengles) { classifier(lwjglNatives) })
    // Skia/skiko runtime for rendering Compose overlays headless (ImageComposeScene).
    if (lwjglNatives == "natives-linux") {
        implementation(libs.compose.desktop.linux.x64)
    } else {
        implementation(compose.desktop.currentOs)
    }
    implementation(libs.kotlinx.coroutines.swing)
    testImplementation(libs.kotlin.test)
}

application {
    mainClass.set("de.robinrehbein.birdy.shots.MainKt")
}

tasks.named<JavaExec>("run") {
    val outDir = rootProject.layout.buildDirectory.dir("shots")
    outputs.upToDateWhen { false }
    workingDir = rootDir
    environment("EGL_PLATFORM", "surfaceless")
    systemProperty("java.awt.headless", "true")
    args(outDir.get().asFile.absolutePath)
}
