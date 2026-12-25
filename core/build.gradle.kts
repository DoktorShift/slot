@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.serialization)
    alias(libs.plugins.androidLibrary)
}

kotlin {
    jvmToolchain(21)
    compilerOptions { freeCompilerArgs.add("-Xexpect-actual-classes") }
    jvm("desktop")
    android {
        namespace = "dev.slot.core"
        compileSdk { version = release(libs.versions.compileSdk.get().toInt()) { minorApiLevel = 2 } }
        minSdk = libs.versions.minSdk.get().toInt()
    }
    wasmJs { browser() }

    sourceSets {
        commonMain.dependencies {
            api(libs.quartz)
            api(libs.coroutines.core)
            api(libs.serialization.json)
            api(libs.ktor.client.core)
            implementation(libs.ktor.client.websockets)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.coroutines.test)
        }
        val jvmCommonMain by creating {
            dependsOn(commonMain.get())
            dependencies {
                implementation(libs.apksig)
                implementation(libs.ktor.client.okhttp)
            }
        }
        val desktopMain by getting {
            dependsOn(jvmCommonMain)
            dependencies {
                implementation(libs.bundletool)
                implementation(libs.keyring)
                val os = System.getProperty("os.name").lowercase().let { if ("mac" in it) "osx" else if ("win" in it) "windows" else "linux" }
                runtimeOnly("com.android.tools.build:aapt2:${libs.versions.aapt2.get()}:$os")
            }
        }
        val desktopTest by getting {
            dependencies { implementation("com.google.zxing:core:3.5.4") }
        }
        androidMain { dependsOn(jvmCommonMain) }
        wasmJsMain.dependencies {
            implementation(libs.ktor.client.js)
            implementation(libs.browser)
        }
    }
}
