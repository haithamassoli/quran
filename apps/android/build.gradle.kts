plugins {
    id("aywabayan.android.application")
    id("androidx.baselineprofile")
    id("org.jetbrains.kotlin.plugin.serialization")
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
        versionCode = 9
        versionName = "1.5.0"
    }

    // Only release keeps the store's application ID. Every other build gets an ID suffix, so it installs next to
    // the Play or GitHub copy with its own data instead of failing on the signature (or making the developer
    // uninstall the copy they read with). Each also has its own name and icon colour in src/<build type>/res.
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        // Release code (R8, no debugger, the baseline profile) under its own ID: what readers will run, to try
        // before a release. Signed with the local debug key, so it never reaches a store.
        create("beta") {
            initWith(getByName("release"))
            applicationIdSuffix = ".beta"
            versionNameSuffix = "-beta"
            signingConfig = signingConfigs.getByName("debug")
            // apps/benchmark has no beta, so the baseline profile plugin takes release's generator for it.
            matchingFallbacks += "release"
        }
    }

    // Beta runs the release code, so it ships release's baseline profile rather than a copy of its own.
    sourceSets.getByName("beta").baselineProfiles.directories += "src/release/generated/baselineProfiles"

    androidResources {
        // The app is in Arabic only; drop the other locales libraries ship.
        localeFilters += listOf("ar")
        // The interface's three fonts, which the first composition opens on the main thread: stored as they are, they are
        // mapped from the APK instead of unpacked into memory. They make it 0.4 MB larger. The pack's fonts end in ttf
        // and are read in the background.
        noCompress += "otf"
    }
}

// The baseline profile (src/release/generated/baselineProfiles, which beta uses too) lists the classes and
// methods that startup, reading and the main screens around the page run, so that the hot ones, and on newer Android
// those of the startup, are compiled when the app is installed instead of interpreted at first. apps/benchmark
// generates it (docs/operations/performance.md). The plugin adds two build types made from release, both signed with
// the local debug key and never published: `nonMinifiedRelease`, which the generator drives, and `benchmarkRelease`
// (profileable rather than debuggable), which the benchmarks measure.
baselineProfile {
    // Generating needs a device and the data pack: only on request, never as part of a build.
    automaticGenerationDuringBuild = false
    saveInSrc = true
}

// The ID of the two build types above, which the plugin makes from release without the suffixes. Without one
// they would replace the store copy on the developer's phone; apps/benchmark drives the app by this ID. Not
// `.benchmark`: that is the ID of the benchmark APK itself (its namespace).
val benchmarkApplicationId = "com.haithamassoli.aywabayan.perf"

// generateBaselineProfile would also save the profile in src/beta: a second copy of several megabytes, which the
// source set above makes unnecessary.
tasks.configureEach {
    if (name == "copyBetaBaselineProfileIntoSrc") enabled = false
}

androidComponents {
    // The plugin also derives a benchmark and a non-minified build type from beta; the benchmarks and the profile
    // generator use the release ones only.
    beforeVariants(selector().withBuildType("benchmarkBeta")) { it.enable = false }
    beforeVariants(selector().withBuildType("nonMinifiedBeta")) { it.enable = false }
    onVariants { variant ->
        if (variant.buildType == "benchmarkRelease" || variant.buildType == "nonMinifiedRelease") {
            variant.applicationId.set(benchmarkApplicationId)
            // Their name and icon colour: the plugin makes these build types, so they have no source set of ours.
            variant.sources.res?.addStaticSourceDirectory("src/perf/res")
        }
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
    implementation(libs.kotlinx.serialization.json)
    // Compiles the baseline profile on install where the store does not (sideloads, local builds).
    implementation(libs.androidx.profileinstaller)
    baselineProfile(projects.apps.benchmark)
    // AGP's built-in Kotlin support does not select the JUnit variant for local tests.
    testImplementation(libs.kotlin.test) {
        capabilities { requireCapability("org.jetbrains.kotlin:kotlin-test-framework-junit") }
    }
}

// AppIconFilesTest compares the icons of the code with the files that the systems take them from.
tasks.withType<Test>().configureEach {
    val manifest = layout.projectDirectory.file("src/main/AndroidManifest.xml").asFile
    val ios = rootProject.layout.projectDirectory.dir("apps/ios")
    val iosFiles =
        ios.asFileTree.matching {
            include("Configuration/Config.xcconfig", "iosApp/Assets.xcassets/AppIcon-*/**")
        }
    inputs.files(manifest, iosFiles).withPropertyName("appIconFiles").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("aywabayan.manifest", manifest.absolutePath)
    systemProperty("aywabayan.ios", ios.asFile.absolutePath)
}
