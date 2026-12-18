import java.io.File

plugins {
    id("aywabayan.kmp.library")
    id("com.google.devtools.ksp")
    id("androidx.room3")
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    jvm()

    sourceSets {
        // Both targets use java.nio for tafsir files and run the same filesystem contract tests.
        configureEach {
            when (name) {
                "androidMain", "jvmMain" -> kotlin.srcDir("src/jvmAndAndroidMain/kotlin")
                "androidHostTest", "jvmTest" -> kotlin.srcDir("src/jvmAndAndroidTest/kotlin")
            }
        }

        commonMain.dependencies {
            api(projects.shared.core)
            api(libs.kotlinx.coroutines.core)
            api(libs.koin.core)
            implementation(libs.androidx.room.runtime)
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.androidx.datastore.preferences.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.core)
        }
        androidMain.dependencies { implementation(libs.ktor.client.okhttp) }
        iosMain.dependencies { implementation(libs.ktor.client.darwin) }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    // KSP has no single multiplatform configuration: the Room compiler runs once per target.
    listOf("kspAndroid", "kspJvm", "kspIosArm64", "kspIosSimulatorArm64").forEach { configuration ->
        add(configuration, libs.androidx.room.compiler)
    }
}

// The JVM tests build fixture databases from the frozen schemas and, when it has been built, check the real
// data pack. `-Paywabayan.packDir=<dir containing quran-data/>` points them at a pack outside this checkout, the
// same property the Android app uses, resolved the same way (relative to the root project). The QURAN_PACK_DIR
// environment variable names the quran-data folder itself and wins over both. When either is given, a missing
// pack fails the pack tests instead of skipping them.
val schemaDirectory = rootProject.layout.projectDirectory.dir("tools/quran-data/schema")
val packDirectory =
    providers
        .environmentVariable("QURAN_PACK_DIR")
        .map {
            rootProject.layout.projectDirectory
                .dir(it)
                .asFile.absolutePath
        }.orElse(
            providers
                .gradleProperty("aywabayan.packDir")
                .map { rootProject.layout.projectDirectory.dir(it) }
                .orElse(rootProject.layout.buildDirectory.dir("quran-pack"))
                .map { it.dir("quran-data").asFile.absolutePath },
        )
val packRequired: Boolean =
    providers.environmentVariable("QURAN_PACK_DIR").isPresent ||
        providers.gradleProperty("aywabayan.packDir").isPresent

fun Test.readsThePack() {
    inputs.dir(schemaDirectory).withPropertyName("schemaDirectory")
    inputs.property("packDirectory", packDirectory)
    inputs.property("packRequired", packRequired)
    // Re-run the pack tests when the pack is (re)built; a missing manifest is a valid input too.
    inputs.files(packDirectory.map { File(it, "manifest.json") }).withPropertyName("packManifest")
    systemProperty("aywabayan.schemaDir", schemaDirectory.asFile.absolutePath)
    systemProperty("QURAN_PACK_DIR", packDirectory.get())
    systemProperty("aywabayan.packRequired", packRequired.toString())
}

// `*Timing` classes assert a wall-clock budget, which a busy machine or a shared CI runner can miss on correct
// code, so the correctness gate leaves them out and `jvmPackTiming` runs them by hand (tools/perf/README.md).
tasks.named<Test>("jvmTest") {
    readsThePack()
    filter.excludeTestsMatching("*Timing")
}

// The classes and classpath come from the JVM test compilation, not from jvmTest: taking them from that task
// would make this one depend on it and run the whole correctness suite first.
val jvmTestCompilation = kotlin.jvm().compilations.getByName("test")
tasks.register<Test>("jvmPackTiming") {
    description = "Times page loads on the real data pack; not part of check (tools/perf/README.md)."
    group = "verification"
    testClassesDirs = jvmTestCompilation.output.classesDirs
    classpath = files(jvmTestCompilation.output.allOutputs, jvmTestCompilation.runtimeDependencyFiles)
    useJUnit()
    readsThePack()
    filter.includeTestsMatching("*Timing")
    // A timing is a measurement, not a result to reuse: every run measures again.
    outputs.upToDateWhen { false }
}
