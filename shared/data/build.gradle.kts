import java.io.File

plugins {
    id("quran.kmp.library")
    id("com.google.devtools.ksp")
    id("androidx.room3")
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    jvm()

    sourceSets {
        commonMain.dependencies {
            api(projects.shared.core)
            api(libs.kotlinx.coroutines.core)
            api(libs.koin.core)
            implementation(libs.androidx.room.runtime)
            implementation(libs.androidx.sqlite.bundled)
            implementation(libs.androidx.datastore.preferences.core)
            implementation(libs.kotlinx.serialization.json)
        }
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
// data pack. `-Pquran.packDir=<dir containing quran-data/>` points them at a pack outside this checkout, the
// same property the Android app uses; the QURAN_PACK_DIR environment variable wins over both.
val schemaDirectory = rootProject.layout.projectDirectory.dir("tools/quran-data/schema")
val packDirectory =
    providers
        .environmentVariable("QURAN_PACK_DIR")
        .orElse(
            providers
                .gradleProperty("quran.packDir")
                .orElse(
                    rootProject.layout.buildDirectory
                        .dir("quran-pack")
                        .map { it.asFile.path },
                ).map { "$it/quran-data" },
        )

tasks.named<Test>("jvmTest") {
    inputs.dir(schemaDirectory).withPropertyName("schemaDirectory")
    inputs.property("packDirectory", packDirectory)
    // Re-run the pack tests when the pack is (re)built; a missing manifest is a valid input too.
    inputs.files(packDirectory.map { File(it, "manifest.json") }).withPropertyName("packManifest")
    systemProperty("quran.schemaDir", schemaDirectory.asFile.absolutePath)
    systemProperty("QURAN_PACK_DIR", packDirectory.get())
}
