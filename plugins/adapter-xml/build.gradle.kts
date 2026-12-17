@file:OptIn(ExperimentalWasmDsl::class)

import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

val omitWasmJsForRelease = providers.gradleProperty("omitWasmJsForRelease").orNull == "true"

group = "cloud.mallne.dicentra.aviator.plugin.adapter"
description = "DiCentra Aviator Adapter for XML Bodies"
version = project.findProperty("VERSION_NAME") ?: "1.0.0-SNAPSHOT"

plugins {
    alias(libs.plugins.mavenPublish)
    alias(libs.plugins.kmp)
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.npm.publish)
}


mavenPublishing {
    publishing {
        repositories {
            maven {
                name = "DiCentraArtefacts"
                url = uri("https://registry.mallne.cloud/repository/DiCentraArtefacts/")
                credentials {
                    username = providers.environmentVariable("NEXUS_USERNAME").getOrElse("")
                    password = providers.environmentVariable("NEXUS_PASSWORD").getOrElse("")
                }
            }
        }
    }

    coordinates(group.toString(), project.name)
    pom {
        name = "DiCentra Aviator XML Adapter"
        description = "DiCentra Aviator Adapter for XML Bodies"
        inceptionYear = "2025"
        developers {
            developer {
                name = "Mallne"
                url = "mallne.cloud"
            }
        }
    }
}

kotlin {
    jvm()
    android {
        namespace = "${project.group}.xml"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_25)
        }
    }
    js {
        nodejs()
        binaries.library()
        generateTypeScriptDefinitions()
        browser()
    }
    if (!omitWasmJsForRelease) {
        wasmJs {
            browser()
            nodejs()
            d8()
        }
    }
    iosX64()
    iosArm64()
    iosSimulatorArm64()
    linuxX64()

    sourceSets {
        val commonMain = getByName("commonMain") {
            dependencies {
                implementation(libs.xmlutil.serialization)
                implementation(libs.kotlinx.serialization.json)
                implementation(project(":core"))
                implementation(libs.ktor.http)
            }
        }
        val jvmTest = getByName("jvmTest") {
            dependencies {
                implementation(kotlin("test"))
            }
        }
    }
    jvmToolchain(25)
}

npmPublish {
    providers.environmentVariable("NODE_HOME").orNull?.let { nodeHome.set(file(it)) }
    organization = "dicentra"
    registries {
        register("nodeRegistry") {
            uri.set("https://registry.mallne.cloud/repository/NodeRegistry/")
            auth.set(providers.environmentVariable("NPM_TOKEN").orNull)
        }
    }
    packages {
        named("js") {
            packageName = "aviator-plugin-adapter-xml"
            version = project.version.toString().replace("-SNAPSHOT", "-snapshot")
        }
    }
}
