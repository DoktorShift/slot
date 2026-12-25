pluginManagement {
    repositories {
        google { mavenContent { includeGroupAndSubgroups("androidx"); includeGroupAndSubgroups("com.android"); includeGroupAndSubgroups("com.google") } }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    // Quartz is published over Nostr + Blossom. Magpie verifies every file against one trusted key.
    id("com.vitorpamplona.magpie") version "0.2.3"
}
magpie {
    group("com.vitorpamplona.crypto")
    group("com.vitorpamplona.schnorr256k1")
    group("com.vitorpamplona.negentropy")
    group("com.vitorpamplona.quartz")
}
dependencyResolutionManagement {
    repositories {
        google { mavenContent { includeGroupAndSubgroups("androidx"); includeGroupAndSubgroups("com.android"); includeGroupAndSubgroups("com.google") } }
        mavenCentral()
    }
}
rootProject.name = "slot"
include(":core", ":ui", ":desktopApp", ":androidApp", ":webApp")
