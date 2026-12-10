plugins {
    id("aywabayan.android.test")
}

// Macrobenchmarks of the Android app: startup, page turning, the page slider, the index drawer, the search and
// the tafsir mode, measured on the `benchmark` build type of apps/android (release code, profileable). They run
// on a device or emulator only, against an app built with the data pack (README, "Measuring performance");
// tools/perf/android-bench.sh runs them and summarises the results.
android {
    namespace = "com.haithamassoli.aywabayan.benchmark"
    targetProjectPath = ":apps:android"
    // The test runs in its own process instead of the app's, so it can kill and restart the app it measures.
    experimentalProperties["android.experimental.self-instrumenting"] = true

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Emulator numbers are for comparing two builds on the same emulator, never absolute claims.
        testInstrumentationRunnerArguments["androidx.benchmark.suppressErrors"] = "EMULATOR"
    }

    buildTypes {
        // Matches the app's `benchmark` build type. This test APK may be debuggable: only the app it measures
        // must not be.
        create("benchmark") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }
}

androidComponents {
    // Measuring a debuggable debug build would measure the wrong thing.
    beforeVariants(selector().all()) { it.enable = it.buildType == "benchmark" }
}

dependencies {
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.uiautomator)
}
