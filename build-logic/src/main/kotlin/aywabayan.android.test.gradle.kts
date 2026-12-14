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
    val sdk = AndroidSdk(libs)
    compileSdk(sdk.compile)

    defaultConfig {
        minSdk = sdk.min
        targetSdk = sdk.target
    }

    // No `lint {}`: Android Lint has no task for a com.android.test module. CI compiles it instead.
}
