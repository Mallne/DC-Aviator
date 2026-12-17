@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)

val omitWasmJsForRelease = providers.gradleProperty("omitWasmJsForRelease").orNull == "true"

group = "cloud.mallne.dicentra.aviator.plugin"
version = project.findProperty("VERSION_NAME") ?: "1.0.0-SNAPSHOT"
description = "Optional constituent authorization plugin for Aviator orchestration."

plugins {
    alias(libs.plugins.kmp)
    alias(libs.plugins.android.library)
    alias(libs.plugins.mavenPublish)
}

mavenPublishing {
    coordinates(group.toString(), "orchestration-authorization")
}

kotlin {
    jvm()
    android {
        namespace = "${project.group}.orchestration.authorization"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
    }
    js {
        nodejs()
        browser()
    }
    if (!omitWasmJsForRelease) {
        wasmJs { browser(); nodejs() }
    }
    iosX64()
    iosArm64()
    iosSimulatorArm64()
    linuxX64()

    sourceSets {
        commonMain.dependencies { api(project(":orchestration:core")) }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
    jvmToolchain(25)
}
