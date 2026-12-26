plugins {
    id("aywabayan.android.test")
    id("androidx.baselineprofile")
}

// Macrobenchmarks of the Android app: startup, page turning, the page slider, the index drawer, the search and
// the tafsir mode, measured on the `benchmarkRelease` build type of apps/android (release code, profileable). And
// the generator of the app's baseline profile, which runs the same journeys on `nonMinifiedRelease`. Both build
// types come from the baseline profile plugin. They run on a device or emulator only, against an app built with
// the data pack (DEVELOPMENT.md, "Measuring performance"); tools/perf/android-bench.sh runs the benchmarks and
// summarises the results.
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
}

baselineProfile {
    // The device connected to adb (ANDROID_SERIAL when there are several), not a Gradle managed device.
    useConnectedDevices = true
}

androidComponents {
    // Measuring a debuggable debug build would measure the wrong thing; only the plugin's two build types run.
    beforeVariants(selector().all()) {
        it.enable = it.buildType == "benchmarkRelease" || it.buildType == "nonMinifiedRelease"
    }
}

dependencies {
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.uiautomator)
}
