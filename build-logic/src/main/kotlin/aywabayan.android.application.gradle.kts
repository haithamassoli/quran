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
    val sdk = AndroidSdk(libs)
    compileSdk(sdk.compile)

    defaultConfig {
        minSdk = sdk.min
        targetSdk = sdk.target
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
