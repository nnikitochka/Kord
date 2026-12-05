import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

dependencies {
    implementation(projects.shared)

    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutinesSwing)

    implementation(libs.compose.uiToolingPreview)
}

compose.desktop {
    application {
        mainClass = "su.nnedition.kord.MainKt"
        jvmArgs("-XX:+UseG1GC", "-XX:G1PeriodicGCInterval=30000")

        nativeDistributions {
            modules("jdk.httpserver")
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.AppImage)
            packageName = "Kord"
            packageVersion = "1.0.0"
        }
    }
}

// Compose's Linux app-image is a directory, so provide a companion launcher
// users can copy into ~/.local/share/applications when they want menu integration.
val appImageDirectory = layout.buildDirectory.dir("compose/binaries/main/app/Kord")
val generateLinuxDesktopEntry = tasks.register("generateLinuxDesktopEntry") {
    val appDir = appImageDirectory
    val desktopFile = layout.buildDirectory.file("compose/binaries/main/app/Kord.desktop")
    outputs.file(desktopFile)
    doLast {
        val app = appDir.get().asFile
        val launcher = app.resolve("bin/Kord").absoluteFile
        val icon = app.resolve("lib/Kord.png").absoluteFile
        require(launcher.isFile) { "Linux app-image launcher not found: $launcher" }
        require(icon.isFile) { "Linux app-image icon not found: $icon" }

        fun quoteExecArgument(value: String) = "\"" + value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("`", "\\`")
            .replace("$", "\\$") + "\""

        desktopFile.get().asFile.apply {
            parentFile.mkdirs()
            writeText(
                """[Desktop Entry]
Type=Application
Name=Kord
Comment=Desktop client for Kordinator
Exec=${quoteExecArgument(launcher.path)}
Icon=${icon.path}
Terminal=false
Categories=AudioVideo;Player;
StartupWMClass=Kord
""".trimIndent() + "\n",
            )
        }
    }
}

tasks.matching { it.name == "packageAppImage" }.configureEach {
    finalizedBy(generateLinuxDesktopEntry)
}


// Build a portable, single-file AppImage from Compose's jpackage app image.
// Install appimagetool and expose it on PATH, or set APPIMAGETOOL to its path.
val appImageTool = providers.environmentVariable("APPIMAGETOOL").orElse("appimagetool")
val portableAppDir = layout.buildDirectory.dir("appimage/AppDir")
val appImageArch = when (System.getProperty("os.arch").lowercase()) {
    "x86_64", "amd64" -> "x86_64"
    "aarch64", "arm64" -> "aarch64"
    else -> throw GradleException(
        "AppImage packaging supports x86_64 and aarch64 Linux hosts; unsupported os.arch='${System.getProperty("os.arch")}'.",
    )
}
val portableAppImage = layout.buildDirectory.file("distributions/Kord-1.0.0-$appImageArch.AppImage")
val cleanPortableAppDir = tasks.register<Exec>("cleanPortableAppDir") {
    executable = "rm"
    args("-rf", portableAppDir.get().asFile.absolutePath)
}
val preparePortableAppDir = tasks.register<Sync>("preparePortableAppDir") {
    group = "distribution"
    dependsOn(cleanPortableAppDir)
    description = "Stages the jpackage app image as an AppImage AppDir."
    dependsOn("packageAppImage")
    from(appImageDirectory)
    from(appImageDirectory.map { it.file("lib/Kord.png") }) {
        into(".")
        rename { "Kord.png" }
    }
    from(layout.projectDirectory.file("appimage/AppRun"))
    from(layout.projectDirectory.file("appimage/Kord.desktop"))
    into(portableAppDir)
}

tasks.register<Exec>("packagePortableAppImage") {
    group = "distribution"
    description = "Builds a single-file portable Linux AppImage using appimagetool."
    dependsOn(preparePortableAppDir)
    inputs.dir(portableAppDir)
    outputs.file(portableAppImage)
    environment("APPIMAGETOOL", appImageTool.get())
    environment("ARCH", appImageArch)
    executable = "sh"
    args(
        "-c",
        "if ! command -v \"${'$'}APPIMAGETOOL\" >/dev/null 2>&1; then echo 'appimagetool was not found. Install it or set APPIMAGETOOL=/path/to/appimagetool.' >&2; exit 127; fi; tmp=\"${'$'}2.tmp.${'$'}${'$'}.AppImage\"; trap 'rm -f -- \"${'$'}tmp\"' EXIT; \"${'$'}APPIMAGETOOL\" \"${'$'}1\" \"${'$'}tmp\" && mv -f -- \"${'$'}tmp\" \"${'$'}2\"",
        "appimage-build",
        portableAppDir.get().asFile.absolutePath,
        portableAppImage.get().asFile.absolutePath,
    )
}
