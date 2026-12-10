import org.gradle.accessors.dm.LibrariesForLibs

plugins {
    // Kotlin comes from AGP's built-in Kotlin support, so there is no `kotlin-android` plugin here.
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("aywabayan.spotless")
    id("aywabayan.detekt")
}

val libs = the<LibrariesForLibs>()

kotlin {
    jvmToolchain(21)
}

android {
    compileSdk {
        version =
            release(
                libs.versions.android.compileSdk
                    .get()
                    .toInt(),
            ) {
                minorApiLevel =
                    libs.versions.android.compileSdkMinor
                        .get()
                        .toInt()
            }
    }

    defaultConfig {
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        targetSdk =
            libs.versions.android.targetSdk
                .get()
                .toInt()
    }

    buildFeatures {
        compose = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    lint {
        quranDefaults(layout.projectDirectory, rootProject.layout.projectDirectory)
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}
