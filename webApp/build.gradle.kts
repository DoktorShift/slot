@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.compose)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    wasmJs {
        outputModuleName = "slot"
        browser { commonWebpackConfig { outputFileName = "slot.js" } }
        binaries.executable()
    }
    sourceSets.wasmJsMain.dependencies {
        implementation(project(":ui"))
        implementation(libs.browser)
    }
}

// The page shows and caches by version, so the number is written into it once, here.
tasks.named<ProcessResources>("wasmJsProcessResources") {
    val version = providers.gradleProperty("slot.version").get()
    inputs.property("version", version)
    filesMatching("index.html") { filter { it.replace("@version@", version) } }
}
