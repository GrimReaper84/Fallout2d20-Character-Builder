import net.ltgt.gradle.errorprone.errorprone

plugins {
    java
    application
    alias(libs.plugins.javafx)
    alias(libs.plugins.runtime)
    alias(libs.plugins.errorprone)
}

group = "de.fallout2d20"
// version: gradle.properties (single source; the release workflow checks the tag against it)

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

// Classpath application, no module-info (ADR-051): Launcher starts the JavaFX App.
application {
    mainClass.set("de.fallout2d20.charbuilder.Launcher")
    applicationName = "Fallout2d20CharacterBuilder"
}

javafx {
    version = libs.versions.javafx.runtime.get()
    modules = listOf("javafx.controls", "javafx.fxml")
}

dependencies {
    compileOnly(libs.jspecify)
    implementation(libs.jackson.databind)
    implementation(libs.controlsfx)
    implementation(libs.miglayout.javafx)
    implementation(libs.ikonli.javafx)
    implementation(libs.ikonli.fontawesome6.pack)
    implementation(libs.pdfbox)

    errorprone(libs.errorprone.core)
    errorprone(libs.nullaway)

    testCompileOnly(libs.jspecify)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.errorprone {
        option("NullAway:AnnotatedPackages", "de.fallout2d20")
        option("NullAway:ExcludedFieldAnnotations", "javafx.fxml.FXML")
        // FXML handlers are called by the FXMLLoader through reflection.
        option("UnusedMethod:ExemptingMethodAnnotations", "javafx.fxml.FXML")
        error("NullAway")
    }
}

tasks.named<JavaCompile>("compileTestJava") {
    options.errorprone {
        disable("NullAway")
    }
}

val osName: String = System.getProperty("os.name").lowercase()

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    // Java preferences written by tests (view state) go to the build folder, not the user's real ones
    // (honoured by the file-based backend on Linux and macOS).
    systemProperty("java.util.prefs.userRoot", layout.buildDirectory.dir("test-prefs").get().asFile.absolutePath)
}

// The tests again, on the Java runtime of the packages (build/image, the same jlink output as in the installers) instead
// of the full JDK: a JDK module missing in runtime.modules fails here and not only in the packages (1.7.0: PDF export on
// macOS). Run by the CI and release workflows.
tasks.register<Test>("testRuntimeImage") {
    group = "verification"
    description = "Runs the tests with the Java runtime of the packages."
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    // Serves its downloads from a local server in jdk.httpserver, a module only the test needs.
    filter {
        excludeTestsMatching("de.fallout2d20.charbuilder.update.DownloadTest")
    }
    // The image as input: a changed module list must run the tests again.
    inputs.files(tasks.named("runtime"))
    val javaExe = if (osName.contains("win")) "java.exe" else "java"
    executable = layout.buildDirectory.file("image/bin/$javaExe").get().asFile.absolutePath
}

// Version for the About dialog, read by AppInfo.
val generateVersionResource = tasks.register("generateVersionResource") {
    group = "build"
    description = "Writes the app version into a resource for the About dialog and the save files."
    val appVersion = project.version.toString()
    val output = layout.buildDirectory.dir("generated/version")
    inputs.property("version", appVersion)
    outputs.dir(output)
    doLast {
        val file = output.get().file("de/fallout2d20/charbuilder/version.properties").asFile
        file.parentFile.mkdirs()
        file.writeText("version=$appVersion\n")
    }
}
sourceSets.main {
    resources.srcDir(generateVersionResource)
}

// The deb takes its icon from a jpackage resource folder (see the jpackage block below).
val linuxIconDir = layout.buildDirectory.dir("jpackage-resources")
val prepareLinuxIcon = tasks.register<Copy>("prepareLinuxIcon") {
    group = "distribution"
    description = "Copies the app icon into the jpackage resource folder for the deb."
    from(layout.projectDirectory.file("packaging/icon.png"))
    into(linuxIconDir)
    rename { "${application.applicationName}.png" }
}

// Runtime image: a jlinked JRE with the app and its libraries on the classpath (ADR-051).
runtime {
    // Portable zip per OS (and architecture on macOS), e.g. Fallout2d20CharacterBuilder-1.0.0-linux.zip.
    imageZip.set(layout.buildDirectory.file(
        "portable/${application.applicationName}-${project.version}-${javafx.platform.classifier}.zip"))
    options.set(listOf("--strip-debug", "--compress", "zip-6", "--no-header-files", "--no-man-pages"))
    // JDK modules of the runtime, declared instead of detected: the detection differs per OS (1.7.0 lost
    // java.desktop on macOS). The same set as the 1.7.0 images; JavaFX needs java.desktop, java.scripting
    // (FXML), java.logging and jdk.unsupported, PDFBox java.desktop and java.xml, Jackson java.sql.
    modules.set(listOf(
        "java.desktop", "java.logging", "java.net.http", "java.prefs", "java.scripting", "java.sql",
        "java.xml", "jdk.jfr", "jdk.unsupported"))
    // Installer for the OS the build runs on (jpackage cannot build for other systems): msi, deb or dmg.
    jpackage {
        // The names of 1.7.0 (app folder, .app bundle, Start menu entry), not the project name.
        imageName = application.applicationName
        installerName = application.applicationName
        appVersion = project.version.toString()
        val common = listOf(
            "--vendor", "GrimReaper84",
            "--description", "Character builder for Fallout: The Roleplaying Game (2d20)",
            "--copyright", "Copyright (c) 2026 GrimReaper84, MIT License")
        // Application icon (generateIcons): ico for Windows, icns for macOS, png for Linux.
        val iconFile = when {
            osName.contains("win") -> "icon.ico"
            osName.contains("mac") -> "icon.icns"
            else -> "icon.png"
        }
        // The icon goes to the app image and the installer step, as with the jlink plugin of 1.7.0.
        val icon = listOf("--icon", layout.projectDirectory.file("packaging/$iconFile").asFile.absolutePath)
        imageOptions = common + icon
        when {
            osName.contains("win") -> {
                installerType = "msi"
                installerOptions = common + icon + listOf(
                    "--win-menu", "--win-menu-group", "Fallout 2d20",
                    "--win-shortcut", "--win-dir-chooser", "--win-per-user-install",
                    // Fixed, so a newer MSI replaces an installed older version.
                    "--win-upgrade-uuid", "3148054a-36fb-40b4-aa75-c97c1b827ad2")
            }
            osName.contains("mac") -> {
                installerType = "dmg"
                installerOptions = common + icon + listOf("--mac-package-identifier", "de.fallout2d20.charbuilder")
            }
            else -> {
                installerType = "deb"
                // jpackage replaces the app image's icon by its default when building the deb from the image,
                // unless the resource folder holds <name>.png (filled by the prepareLinuxIcon task).
                installerOptions = common + icon + listOf(
                    "--resource-dir", linuxIconDir.get().asFile.absolutePath,
                    "--linux-package-name", "fallout2d20-character-builder",
                    "--linux-shortcut", "--linux-menu-group", "Game")
            }
        }
    }
}

// Beta menu with the test characters (E9): only for development runs. Deliberately not in
// applicationDefaultJvmArgs, which would end up in the start scripts and the installers.
tasks.named<JavaExec>("run") {
    systemProperty("charbuilder.beta", layout.projectDirectory.dir("src/test/resources").asFile.absolutePath)
}

// Recreates the generated test characters in src/test/resources/samples (E9); run by hand, not by build.
tasks.register<JavaExec>("generateSamples") {
    group = "development"
    description = "Writes the generated sample characters for the Beta menu."
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("de.fallout2d20.charbuilder.samples.GenerateSamples")
    args(layout.projectDirectory.dir("src/test/resources/samples").asFile.absolutePath)
}

// Draws the application icon (window PNGs and installer icons) from the Font Awesome radiation glyph; run by hand.
tasks.register<JavaExec>("generateIcons") {
    group = "development"
    description = "Writes the window and installer icons."
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("de.fallout2d20.charbuilder.icons.GenerateIcons")
    systemProperty("java.awt.headless", "true")
    args(
        layout.projectDirectory.dir("src/main/resources/de/fallout2d20/charbuilder").asFile.absolutePath,
        layout.projectDirectory.dir("packaging").asFile.absolutePath)
}

// Easter egg: about one build in ten also "tries" a TempleOS target, fails it and carries on.
// -PtempleOs forces it. The task never fails the build.
val templeOsBuild = tasks.register("templeOsBuild") {
    group = "build"
    description = "Tries to build for TempleOS."
    val forced = providers.gradleProperty("templeOs").isPresent
    mustRunAfter(tasks.check)
    doLast {
        if (!forced && kotlin.random.Random.nextInt(10) != 0) {
            return@doLast
        }
        logger.lifecycle("Configuring additional target: TempleOS (x86_64, ring 0, 640x480, 16 colors)")
        logger.lifecycle("Starting divine compatibility check...")
        logger.lifecycle("Checking developer compatibility")
        logger.warn("WARNING: Developer identifies as queer!")
        logger.error("ERROR: God does not approve!")
        logger.warn("WARNING: Developer has no intention of changing anything.")
        logger.lifecycle("RESULT: Working as intended.")
        logger.lifecycle("TempleOS build aborted. Continuing with the other targets.")
    }
}
tasks.named("build") {
    dependsOn(templeOsBuild)
}

// The icon is passed as an option, not a declared input: rebuild the images when it changes.
// runtime copies build/jre into build/image but does not declare it as input: a changed module list left a stale image.
tasks.named("runtime") {
    inputs.dir(layout.buildDirectory.dir("jre"))
}
tasks.named("jpackageImage") {
    inputs.dir(layout.projectDirectory.dir("packaging"))
    // Both read build/jre, but the plugin does not order them; Gradle 9 then fails "jpackage runtimeZip".
    dependsOn(tasks.named("runtime"))
}
tasks.named("jpackage") {
    inputs.dir(layout.projectDirectory.dir("packaging"))
    if (!osName.contains("win") && !osName.contains("mac")) {
        dependsOn(prepareLinuxIcon)
    }
}
