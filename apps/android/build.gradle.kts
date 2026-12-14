plugins {
    id("aywabayan.android.application")
    id("androidx.baselineprofile")
}

// When a pack has been built, its `quran-data/` folder becomes the APK asset folder `quran-data/`; builds
// without one (e.g. CI) still work and the app reports the pack as missing. PNGs stay uncompressed in the
// APK (AGP's default), so the line images can be read in place.
val quranPackDir: File =
    providers
        .gradleProperty("aywabayan.packDir")
        .map { rootDir.resolve(it) }
        .getOrElse(rootDir.resolve("build/quran-pack"))

// Share one staged pack between variants. Never expose the surrounding development workspace as assets.
abstract class MobilePackTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val source: DirectoryProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val script: RegularFileProperty

    @get:OutputDirectory
    abstract val output: DirectoryProperty

    @get:Inject
    abstract val executor: ExecOperations

    @TaskAction
    fun stage() {
        val directory = output.get().asFile
        directory.deleteRecursively()
        executor.exec {
            commandLine("python3", script.get().asFile, source.get().asFile, directory.resolve("quran-data"))
        }
    }
}

val mobilePack =
    tasks.register<MobilePackTask>("stageMobilePack") {
        source.set(quranPackDir.resolve("quran-data"))
        script.set(rootDir.resolve("tools/quran-data/mobile_pack.py"))
    }

// Optional local overrides for Wahy downloads. Supply a folder of <slug>.db files in a development
// build with `-Paywabayan.tafsirsDir=build/downloadable-tafsirs`.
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
        versionName = "1.0.0"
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
            variant.sources.assets?.addGeneratedSourceDirectory(mobilePack, MobilePackTask::output)
        }
        if (bundleTafsirs != null && variant.buildType == "debug") {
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
    // AGP's built-in Kotlin support does not select the JUnit variant for local tests.
    testImplementation(libs.kotlin.test) {
        capabilities { requireCapability("org.jetbrains.kotlin:kotlin-test-framework-junit") }
    }
}
