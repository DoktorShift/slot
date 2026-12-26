import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.compose)
    alias(libs.plugins.composeCompiler)
}

kotlin { jvmToolchain(21) }

dependencies {
    implementation(project(":ui"))
    // -Pslot.for=windows or linux collects what those systems need, see tools/installers.
    implementation(when (providers.gradleProperty("slot.for").orNull) { "windows" -> compose.desktop.windows_x64; "linux" -> compose.desktop.linux_x64; else -> compose.desktop.currentOs })
    implementation(libs.coroutines.swing)
    testImplementation(kotlin("test-junit"))
    testImplementation("org.jetbrains.compose.ui:ui-test-junit4:${libs.versions.compose.get()}")
    testImplementation(libs.coroutines.test)
}

/** Everything slot needs to run, without a Java runtime, for tools/installers. */
tasks.register<Sync>("parts") {
    from(tasks.jar, configurations.runtimeClasspath)
    into(layout.buildDirectory.dir(providers.gradleProperty("slot.for").map { "parts/$it" }.orElse("parts/here")))
}

compose.desktop.application {
    mainClass = "dev.slot.desktop.MainKt"
    jvmArgs += listOf("-Xmx1200m", "-Dslot.version=${providers.gradleProperty("slot.version").get()}", "--add-opens=java.desktop/sun.awt=ALL-UNNAMED", "-Dslf4j.internal.verbosity=ERROR")
    buildTypes.release.proguard.isEnabled = false
    nativeDistributions {
        targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Rpm)
        packageName = "slot"
        packageVersion = providers.gradleProperty("slot.version").get()
        description = "Puts the app you built into Zapstore and keeps it up to date"
        copyright = "© 2026 slot"
        vendor = "slot"
        modules("java.naming", "java.net.http", "jdk.httpserver", "jdk.unsupported", "jdk.crypto.ec", "java.management", "java.logging", "java.sql", "java.xml")
        fileAssociation("application/vnd.android.package-archive", "apk", "Android app")
        fileAssociation("application/x-authorware-bin", "aab", "Android app bundle")
        fileAssociation("application/x-slot-recovery", "slotrecovery", "slot recovery file")
        macOS {
            // Apple's packaging tool refuses versions that start with 0. tools/package-mac.sh puts the real one in afterwards.
            packageVersion = providers.gradleProperty("slot.version").get().let { if (it.startsWith("0.")) "1" + it.drop(1) else it }
            iconFile = file("icons/Slot.icns")
            bundleID = "dev.slot.desktop"
            dockName = "slot"
            appCategory = "public.app-category.developer-tools"
        }
        windows {
            iconFile = file("icons/Slot.ico")
            menuGroup = "slot"
            shortcut = true
            dirChooser = false
            perUserInstall = true
            upgradeUuid = "3f5b7b0a-3b5e-4a63-9d0c-6f3c5f0e8a51"
        }
        linux {
            iconFile = file("icons/slot.png")
            packageName = "slot"
            shortcut = true
            appCategory = "Development"
        }
    }
}
