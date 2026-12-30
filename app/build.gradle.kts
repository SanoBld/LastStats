import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val versionProps = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}
val appVersionName: String =
    providers.gradleProperty("versionName").orNull ?: versionProps.getProperty("VERSION_NAME")
val appVersionCode: Int =
    providers.gradleProperty("versionCode").orNull?.toInt() ?: versionProps.getProperty("VERSION_CODE").toInt()

val internalKeys: String =
    (providers.gradleProperty("LS_KEYS").orNull ?: System.getenv("LS_KEYS") ?: "")
        .replace("\r", "").replace("\n", "")
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")

android {
    namespace = "com.sanobld.laststats"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.example.laststats_mobile"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField("String", "LS_KEYS", "\"$internalKeys\"")
        buildConfigField("String", "GITHUB_REPO", "\"SanoBld/LastStats\"")
    }

    // The signing key is not in the repository: CI writes release.keystore from
    // the LS_KEYSTORE secret. Without it, the machine's own debug key is used.
    val releaseKey = rootProject.file("release.keystore")
    signingConfigs {
        if (releaseKey.exists()) {
            create("shared") {
                storeFile = releaseKey
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }
    val apkSigning = signingConfigs.findByName("shared") ?: signingConfigs.getByName("debug")

    buildTypes {
        debug {
            signingConfig = apkSigning
        }
        release {
            signingConfig = apkSigning
            // R8 shrinks and optimizes code and resources (smaller APK, less RAM, faster and
            // smoother). Checked on an emulator. Build with -Pr8=false to turn it off.
            val r8 = providers.gradleProperty("r8").map { it.toBoolean() }.getOrElse(true)
            isMinifyEnabled = r8
            isShrinkResources = r8
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    splits {
        abi {
            isEnable = project.hasProperty("abiSplits")
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        generateLocaleConfig = true
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

// Split APKs get abi * 1000 + versionCode, like the old Flutter build did.
// Without this, people who installed an old split APK (code 2035...) can't update.
val abiCodes = mapOf("armeabi-v7a" to 1, "arm64-v8a" to 2, "x86_64" to 4)
androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            val abi = output.filters
                .find { it.filterType == com.android.build.api.variant.FilterConfiguration.FilterType.ABI }
                ?.identifier
            val abiCode = abiCodes[abi] ?: return@forEach
            output.versionCode.set(abiCode * 1000 + appVersionCode)
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// The shared code lives in :shared. Ignore any old copy that is still in this module.
// Android-only code goes in the "system" package.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
    exclude(
        "**/com/sanobld/laststats/core/**",
        "**/com/sanobld/laststats/data/**",
        "**/com/sanobld/laststats/domain/**",
        "**/com/sanobld/laststats/ui/**",
        "**/com/sanobld/laststats/AppContainer.kt",
    )
}

dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    // Installs the baseline profile (src/main/baseline-prof.txt) for APKs installed outside a store
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.palette)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)
    implementation(libs.camerax.core)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    implementation(libs.mlkit.barcode)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
