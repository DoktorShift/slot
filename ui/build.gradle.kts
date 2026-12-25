@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.compose)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "androidx.compose.foundation.ExperimentalFoundationApi",
            "androidx.compose.ui.ExperimentalComposeUiApi",
        )
    }
    jvm("desktop")
    android {
        namespace = "dev.slot.ui"
        compileSdk { version = release(libs.versions.compileSdk.get().toInt()) { minorApiLevel = 2 } }
        minSdk = libs.versions.minSdk.get().toInt()
        androidResources.enable = true
    }
    wasmJs { browser() }

    sourceSets {
        commonMain.dependencies {
            api(project(":core"))
            api(libs.compose.runtime)
            api(libs.compose.foundation)
            api(libs.compose.ui)
            api(libs.compose.material3)
            api(libs.compose.resources)
            implementation("org.jetbrains.compose.ui:ui-backhandler:${libs.versions.compose.get()}")
        }
        val skiaMain by creating { dependsOn(commonMain.get()) }
        val desktopMain by getting { dependsOn(skiaMain) }
        wasmJsMain {
            dependsOn(skiaMain)
            dependencies { implementation(libs.browser) }
        }
        androidMain.dependencies { implementation(libs.activity.compose) }
    }
}

compose.resources {
    packageOfResClass = "dev.slot.ui.res"
    publicResClass = true
}
