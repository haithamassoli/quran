plugins {
    id("aywabayan.android.application")
    id("androidx.baselineprofile")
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

// Downloadable tafsirs have no download server yet. For development, `-Paywabayan.tafsirsDir=<folder of
// <slug>.db files>` (the tafsir builder's output, e.g. build/downloadable-tafsirs) bundles them as the asset folder
// `downloadable-tafsirs/`, which the app installs them from. Off by default: together they are about 300 MB, and a
// build without them shows the books as not available yet.
val tafsirsDir: File? =
    providers
        .gradleProperty("aywabayan.tafsirsDir")
        .map { rootDir.resolve(it) }
        .orNull

/** Copies the `.db` files of [source] into `downloadable-tafsirs/` under [output], the shape AGP adds as assets. */
abstract class BundleTafsirsTask : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val source: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @TaskAction
    fun bundle() {
        val target = output.get().asFile.resolve("downloadable-tafsirs")
        target.deleteRecursively()
        target.mkdirs()
        source.files.forEach { it.copyTo(target.resolve(it.name)) }
    }
}

val bundleTafsirs =
    tafsirsDir?.let { directory ->
        require(directory.isDirectory) { "aywabayan.tafsirsDir: no folder at $directory" }
        tasks.register<BundleTafsirsTask>("bundleTafsirs") {
            source.from(fileTree(directory) { include("*.db") })
        }
    }

android {
    namespace = "com.haithamassoli.aywabayan"

    defaultConfig {
        applicationId = "com.haithamassoli.aywabayan"
        versionCode = 1
        versionName = "0.1.0"
    }

    androidResources {
        // The app is in Arabic only; drop the other locales libraries ship.
        localeFilters += listOf("ar")
    }
}

// The baseline profile (src/release/generated/baselineProfiles) lists the classes and methods that startup, page
// turning, the index, the search and the tafsir mode run, so that they are compiled ahead of time when the app is
// installed instead of interpreted at first. apps/benchmark generates it (README, "Measuring performance"). The
// plugin adds two build types made from release, both signed with the local debug key and never published:
// `nonMinifiedRelease`, which the generator drives, and `benchmarkRelease` (profileable rather than debuggable),
// which the benchmarks measure.
baselineProfile {
    // Generating needs a device and the data pack: only on request, never as part of a build.
    automaticGenerationDuringBuild = false
    saveInSrc = true
}

androidComponents {
    onVariants { variant ->
        if (quranPackDir.resolve("quran-data").isDirectory) {
            variant.sources.assets?.addStaticSourceDirectory(quranPackDir.absolutePath)
        }
        if (bundleTafsirs != null) {
            variant.sources.assets?.addGeneratedSourceDirectory(bundleTafsirs, BundleTafsirsTask::output)
        }
    }
}

dependencies {
    implementation(projects.shared.ui)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.koin.android)
    // Compiles the baseline profile on install where the store does not (sideloads, local builds).
    implementation(libs.androidx.profileinstaller)
    baselineProfile(projects.apps.benchmark)
}
