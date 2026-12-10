plugins {
    id("aywabayan.android.application")
}

// The offline data pack (tools/quran-data/build_data.py) holds licensed material that is never committed.
// When a pack has been built, its `quran-data/` folder becomes the APK asset folder `quran-data/`; builds
// without one (e.g. CI) still work and the app reports the pack as missing. PNGs stay uncompressed in the
// APK (AGP's default), so the line images can be read in place.
val quranPackDir: File =
    providers
        .gradleProperty("aywabayan.packDir")
        .map { rootDir.resolve(it) }
        .getOrElse(rootDir.resolve("build/quran-pack"))

android {
    namespace = "com.haithamassoli.aywabayan"

    defaultConfig {
        applicationId = "com.haithamassoli.aywabayan"
        versionCode = 1
        versionName = "0.1.0"
    }

    androidResources {
        // The app is translated into these languages only; drop the other locales libraries ship.
        localeFilters += listOf("en", "ar")
    }
}

androidComponents {
    onVariants { variant ->
        if (quranPackDir.resolve("quran-data").isDirectory) {
            variant.sources.assets?.addStaticSourceDirectory(quranPackDir.absolutePath)
        }
    }
}

dependencies {
    implementation(projects.shared.ui)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.koin.android)
}
