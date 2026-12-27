// Build tools only (not shipped in the app): AGP and Android Lint still pull Bouncy Castle 1.80,
// which has a known flaw in signature checking (CVE-2026-12860), fixed in 1.85.
// Gradle plugins (AGP).
buildscript {
    dependencies {
        constraints {
            listOf("bcprov", "bcpkix", "bcutil").forEach { lib ->
                classpath("org.bouncycastle:$lib-jdk18on:1.87")
            }
        }
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.ksp) apply false
}

// Tools each module downloads for itself (androidLintTool).
allprojects {
    configurations.configureEach {
        resolutionStrategy.force(listOf("bcprov", "bcpkix", "bcutil").map { "org.bouncycastle:$it-jdk18on:1.87" })
    }
}
