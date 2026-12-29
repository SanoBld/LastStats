import java.time.Year
import java.util.Properties
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

val versionProps = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}
val appVersionName: String =
    providers.gradleProperty("versionName").orNull ?: versionProps.getProperty("VERSION_NAME")

// Installers need a plain x.y.z with a major version of 1 or more.
val packageVersionName: String = appVersionName.substringBefore('-').let { v ->
    if (Regex("\\d+\\.\\d+\\.\\d+").matches(v) && !v.startsWith("0.")) v else "1.0.0"
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutines.swing)
    // Windows: colours the native title bar with the app theme (DWM) and names the app for its notifications
    implementation("net.java.dev.jna:jna:5.19.1")
}

compose.desktop {
    application {
        mainClass = "com.sanobld.laststats.desktop.MainKt"
        // Lower idle memory: G1 hands unused heap back to the system and shares equal strings
        // (song and artist names repeat a lot in the scrobble history).
        jvmArgs += listOf(
            "-XX:+UseG1GC",
            "-XX:+UseStringDeduplication",
            "-XX:MinHeapFreeRatio=10",
            "-XX:MaxHeapFreeRatio=30",
            "-XX:G1PeriodicGCInterval=60000",
        )

        nativeDistributions {
            // Windows: the installer is made with Inno Setup (desktop/installer.iss), not jpackage
            targetFormats(TargetFormat.Dmg, TargetFormat.Deb, TargetFormat.Rpm)
            packageName = "LastStats"
            packageVersion = packageVersionName
            // Shown in the properties of the app on every system: Windows "Details" tab (file description,
            // company, copyright, version), the macOS "Get Info" window and the Linux package managers
            description = "LastStats - Last.fm and ListenBrainz listening statistics"
            vendor = "SanoBld"
            copyright = "Copyright \u00A9 ${Year.now().value} SanoBld. Free software under the GNU GPL v3."
            licenseFile.set(rootProject.file("LICENSE"))
            modules("java.instrument", "java.management", "java.naming", "java.sql", "jdk.unsupported")

            windows {
                iconFile.set(project.file("icons/icon.ico"))
                menuGroup = "LastStats"
                // Same id as the Inno Setup installer (desktop/installer.iss), so both update one entry
                upgradeUuid = "8F2E4C1A-9B3D-4E5F-A123-1234567890AB"
                shortcut = true
            }
            macOS {
                iconFile.set(project.file("icons/icon.icns"))
                bundleID = "com.sanobld.laststats"
                packageName = "LastStats"
                dockName = "LastStats"
                // "Music" in Finder and Launchpad, and the build number shown next to the version
                appCategory = "public.app-category.music"
                packageBuildVersion = packageVersionName
                dmgPackageVersion = packageVersionName
                minimumSystemVersion = "12.0"
            }
            linux {
                iconFile.set(project.file("icons/icon.png"))
                packageName = "laststats"
                // jpackage writes "Maintainer: vendor <this>": it must be an address
                debMaintainer = "117576435+SanoBld@users.noreply.github.com"
                appCategory = "Audio"
                // Freedesktop menu: Sound & Video, with a menu entry for the app
                menuGroup = "AudioVideo;Audio;"
                shortcut = true
                rpmLicenseType = "GPL-3.0-or-later"
                appRelease = "1"
            }
        }
    }
}
