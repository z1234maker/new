import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("multiplatform")
    kotlin("plugin.compose")
    kotlin("plugin.serialization")
    id("com.android.application")
    id("org.jetbrains.compose")
}

val configDir = layout.buildDirectory.dir("generated/config")
val generateConfig by tasks.registering {
    val url = providers.gradleProperty("SUPABASE_URL").get()
    val key = providers.gradleProperty("SUPABASE_KEY").get()
    val out = configDir
    inputs.property("url", url)
    inputs.property("key", key)
    outputs.dir(out)
    doLast {
        out.get().file("Config.kt").asFile.writeText(
            "package tajer\nobject Config { const val URL = \"$url\"; const val KEY = \"$key\" }\n"
        )
    }
}

kotlin {
    jvmToolchain(17)
    androidTarget()
    jvm("desktop")
    sourceSets {
        commonMain {
            kotlin.srcDir(generateConfig)
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation("io.ktor:ktor-client-core:3.0.3")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
            }
        }
        androidMain.dependencies {
            implementation("androidx.activity:activity-compose:1.9.3")
            implementation("io.ktor:ktor-client-okhttp:3.0.3")
        }
        val desktopMain by getting {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation("io.ktor:ktor-client-cio:3.0.3")
            }
        }
    }
}

android {
    namespace = "tajer"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.tajer.system"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }
}

compose.desktop {
    application {
        mainClass = "tajer.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe)
            packageName = "TajerSystem"
            packageVersion = "1.0.0"
            modules("jdk.unsupported")
            windows {
                iconFile.set(project.file("icons/logo.ico"))
                menu = true
                upgradeUuid = "8d0b7b5e-3f0a-4d0a-9c3e-5a1f2b7c9e11"
            }
        }
    }
}
