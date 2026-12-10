import org.gradle.accessors.dm.LibrariesForLibs

// A `com.android.test` module: a test APK that drives another module's app from outside, as Macrobenchmark
// needs (apps/benchmark). It ships in the same AGP artifact as `com.android.application`, so build-logic needs
// no other plugin marker for it.
plugins {
    // Kotlin comes from AGP's built-in Kotlin support, as for the app.
    id("com.android.test")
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
        // Macrobenchmark needs API 23 and the app 26; the app's minimum keeps the two from drifting apart.
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        targetSdk =
            libs.versions.android.targetSdk
                .get()
                .toInt()
    }

    // No `lint {}`: Android Lint has no task for a com.android.test module. CI compiles it instead.
}
