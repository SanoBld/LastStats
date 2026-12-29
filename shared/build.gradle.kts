import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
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
        // A secret pasted with line breaks must not break the generated Kotlin file.
        .replace("\r", "").replace("\n", "")
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("$", "\\$")

val internalSecrets: String =
    (providers.gradleProperty("LS_SECRETS").orNull ?: System.getenv("LS_SECRETS") ?: "")
        // A secret pasted with line breaks must not break the generated Kotlin file.
        .replace("\r", "").replace("\n", "")
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("$", "\\$")

// Google sign-in of the cloud sync (OAuth client of type "TVs and Limited Input devices").
val googleId: String = (providers.gradleProperty("LS_GOOGLE_ID").orNull ?: System.getenv("LS_GOOGLE_ID") ?: "").filter { it.isLetterOrDigit() || it in "-._" }
val googleSecret: String = (providers.gradleProperty("LS_GOOGLE_SECRET").orNull ?: System.getenv("LS_GOOGLE_SECRET") ?: "").filter { it.isLetterOrDigit() || it in "-_" }

// Version and internal keys for every platform, written as a Kotlin file.
val buildKeysDir = layout.buildDirectory.dir("generated/buildkeys")
val generateBuildKeys = tasks.register("generateBuildKeys") {
    inputs.property("versionName", appVersionName)
    inputs.property("versionCode", appVersionCode)
    inputs.property("keys", internalKeys)
    inputs.property("secrets", internalSecrets)
    inputs.property("googleId", googleId)
    inputs.property("googleSecret", googleSecret)
    outputs.dir(buildKeysDir)
    doLast {
        val dir = buildKeysDir.get().asFile.resolve("com/sanobld/laststats/core")
        dir.mkdirs()
        dir.resolve("BuildKeys.kt").writeText(
            "package com.sanobld.laststats.core\n\n" +
                "object BuildKeys {\n" +
                "    const val VERSION_NAME = \"$appVersionName\"\n" +
                "    const val VERSION_CODE = $appVersionCode\n" +
                "    const val LS_KEYS = \"$internalKeys\"\n" +
                "    const val LS_SECRETS = \"$internalSecrets\"\n" +
                "    const val LS_GOOGLE_ID = \"$googleId\"\n" +
                "    const val LS_GOOGLE_SECRET = \"$googleSecret\"\n" +
                "}\n",
        )
    }
}


// Search of the settings: every text shown on a settings page is indexed at build time, so a setting
// added later is found by the search with no extra work. A page file maps to its route through the
// page function SettingsPages.open pushes, its file name, or a "// settings-search: <route>" line.
val settingsIndexDir = layout.buildDirectory.dir("generated/settingsindex")
val settingsSrcDir = file("src/commonMain/kotlin/com/sanobld/laststats/ui/screens/settings")
val stringsFile = file("src/commonMain/kotlin/com/sanobld/laststats/core/Strings.kt")
val generateSettingsIndex = tasks.register("generateSettingsIndex") {
    inputs.dir(settingsSrcDir)
    inputs.file(stringsFile)
    outputs.dir(settingsIndexDir)
    doLast {
        val lKeys = Regex("""val (\w+): String get\(\) = s\("([^"]+)"\)""").findAll(stringsFile.readText())
            .associate { it.groupValues[1] to it.groupValues[2] }
        val files = settingsSrcDir.listFiles { f -> f.name.endsWith(".kt") }.orEmpty().sortedBy { it.name }
        val hub = files.first { it.name == "SettingsPage.kt" }.readText()
        val pageRoute = Regex(""""(\w+)" -> nav\.push\("[^"]*"\) \{ (\w+)\(""").findAll(hub)
            .associate { it.groupValues[2] to it.groupValues[1] }
        val skip = setOf("SettingsPage.kt", "SettingsKeywords.kt", "SettingsLogic.kt", "SettingsHelpers.kt", "SettingsRows.kt")
        val noise = Regex("err|fail|toast|success|saved|loading|retry|cancel|confirm|^common|^ok$")
        val byRoute = sortedMapOf<String, MutableSet<String>>()
        for (f in files) {
            if (f.name in skip) continue
            val text = f.readText()
            val route = Regex("""// settings-search: (\w+)""").find(text)?.groupValues?.get(1)
                ?: pageRoute.entries.firstOrNull { Regex("fun ${it.key}\\(").containsMatchIn(text) }?.value
                ?: pageRoute.entries.filter { f.name.startsWith(it.key.removeSuffix("Page")) }
                    .maxByOrNull { it.key.length }?.value
                ?: continue
            val keys = byRoute.getOrPut(route) { linkedSetOf() }
            Regex("""\btx\("([a-zA-Z0-9_]+)"""").findAll(text).forEach { m ->
                val k = m.groupValues[1]
                if (!noise.containsMatchIn(k)) keys.add("tx_" + k.lowercase())
            }
            Regex("""\bL\.(\w+)\b(?!\s*\()""").findAll(text).forEach { m ->
                val k = lKeys[m.groupValues[1]] ?: return@forEach
                if (!noise.containsMatchIn(m.groupValues[1].lowercase()) && !noise.containsMatchIn(k)) keys.add(k)
            }
        }
        val out = StringBuilder("package com.sanobld.laststats.ui.screens.settings\n\n")
        out.append("/** Generated by generateSettingsIndex: route of a settings page, then the string keys it shows. */\n")
        out.append("internal val settingsSearchIndex: List<Pair<String, String>> = listOf(\n")
        for ((route, keys) in byRoute) out.append("    \"$route\" to \"${keys.joinToString(" ")}\",\n")
        out.append(")\n")
        val dir = settingsIndexDir.get().asFile.resolve("com/sanobld/laststats/ui/screens/settings")
        dir.mkdirs()
        dir.resolve("SettingsSearchIndex.kt").writeText(out.toString())
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
        // kotlinx-datetime 0.7 (needed by Material 3 1.9) moved Instant/Clock to kotlin.time.
        optIn.add("kotlin.time.ExperimentalTime")
    }

    android {
        namespace = "com.sanobld.laststats.shared"
        compileSdk {
            version = release(37) { minorApiLevel = 2 }
        }
        minSdk = 26
        // Needed so that the Compose resources are packaged in the Android library.
        androidResources.enable = true
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    jvm("desktop") {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(files(buildKeysDir).builtBy(generateBuildKeys))
            kotlin.srcDir(files(settingsIndexDir).builtBy(generateSettingsIndex))
            dependencies {
                api(compose.runtime)
                api(compose.foundation)
                api(libs.compose.material3)
                api(compose.ui)
                api(compose.components.resources)
                api(compose.materialIconsExtended)
                api(libs.kotlinx.coroutines.core)
                api(libs.kotlinx.datetime)
                api(libs.material.kolor)
                // Material 3 Expressive shapes (RoundedPolygon, Morph), the same engine as MaterialShapes.
                implementation(libs.androidx.graphics.shapes)
                implementation(libs.kotlinx.serialization.json)
                implementation(libs.androidx.datastore.preferences)
                implementation(libs.okio)
                implementation(libs.ktor.client.core)
                // Raw TCP / UDP sockets (all platforms): the Devices page links the person's devices on the local network
                implementation(libs.ktor.network)
                api(libs.androidx.room.runtime)
                implementation(libs.androidx.sqlite.bundled)
            }
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        androidMain.dependencies {
            api(libs.androidx.appcompat)
            api(libs.androidx.core.ktx)
            api(libs.androidx.activity.compose)
            api(libs.kotlinx.coroutines.android)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.androidx.webkit)
            implementation(libs.media3.exoplayer)
            implementation(libs.media3.exoplayer.hls)
            implementation(libs.camerax.core)
            implementation(libs.camerax.camera2)
            implementation(libs.camerax.lifecycle)
            implementation(libs.camerax.view)
            implementation(libs.mlkit.barcode)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        val desktopMain by getting {
            dependencies {
                api(libs.kotlinx.coroutines.swing)
                implementation(libs.ktor.client.okhttp)
                implementation(libs.jlayer)
            }
        }
    }
}

dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspDesktop", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)

    // Media3 brings an older Guava with a known security problem: ask for the fixed one.
    constraints {
        add("androidMainImplementation", libs.guava)
    }
}

compose.resources {
    packageOfResClass = "com.sanobld.laststats.resources"
}
