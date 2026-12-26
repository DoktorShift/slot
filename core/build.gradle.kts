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
                // Bundletool still asks for older ones with known holes. slot doesn't use them itself; naming them here raises them.
                runtimeOnly("com.google.guava:guava:33.8.0-jre")
                runtimeOnly("com.google.protobuf:protobuf-java:3.25.9")
                runtimeOnly("com.google.protobuf:protobuf-java-util:3.25.9")
                runtimeOnly("org.bitbucket.b_c:jose4j:0.9.6")
                implementation(libs.keyring)
                // Normally for this computer. tools/installers builds the packages for the other systems with -Pslot.for=windows or linux.
                val os = providers.gradleProperty("slot.for").orNull ?: System.getProperty("os.name").lowercase().let { if ("mac" in it) "osx" else if ("win" in it) "windows" else "linux" }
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
