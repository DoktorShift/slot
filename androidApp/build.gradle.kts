plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

val keystore = providers.environmentVariable("SLOT_KEYSTORE")

android {
    namespace = "dev.slot.android"
    compileSdk { version = release(libs.versions.compileSdk.get().toInt()) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "dev.slot.android"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.compileSdk.get().toInt()
        versionCode = providers.gradleProperty("slot.versionCode").get().toInt()
        versionName = providers.gradleProperty("slot.version").get()
    }
    androidResources { generateLocaleConfig = true }
    buildFeatures { buildConfig = false }
    // The key comes from the environment of whoever releases slot. It never lives in this folder.
    if (keystore.isPresent) signingConfigs.create("release") {
        storeFile = file(keystore.get())
        storePassword = System.getenv("SLOT_KEYSTORE_PASSWORD")
        keyAlias = System.getenv("SLOT_KEY_ALIAS")
        keyPassword = System.getenv("SLOT_KEY_PASSWORD") ?: System.getenv("SLOT_KEYSTORE_PASSWORD")
    }
    buildTypes {
        debug { applicationIdSuffix = ".test" }
        release {
            // Shrinking changes code that signs other people's apps. It stays off until that build has been tested on phones.
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }
    packaging {
        resources.excludes += setOf("META-INF/{AL2.0,LGPL2.1,DEPENDENCIES,LICENSE*,NOTICE*,INDEX.LIST,*.kotlin_module}", "META-INF/versions/**", "DebugProbesKt.bin")
    }
    // Every phone Android 8 or newer runs on, and nothing else.
    defaultConfig.ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    lint { checkReleaseBuilds = false }
}

kotlin { jvmToolchain(21) }

dependencies {
    implementation(project(":ui"))
    implementation(libs.activity.compose)
    implementation(libs.work)
}
