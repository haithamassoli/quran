plugins {
    id("aywabayan.kmp.library")
    // The backup file's format (backup/), read and written by the apps and, through the JS facade, the web app.
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    jvm()

    sourceSets {
        commonMain.dependencies { implementation(libs.kotlinx.serialization.json) }
    }

    js {
        // Consumed by apps/web as the `@aywabayan/core` workspace package (see package.json next to this file).
        // The compiled module is `aywabayan-core-kotlin.mjs`; the package entry `aywabayan-core.mjs` wraps it.
        outputModuleName = "aywabayan-core-kotlin"
        // The output has a module for each Kotlin file (gradle.properties), so that a feature of the web app downloads
        // the few it uses. Without this field in the package.json that Gradle writes beside them, the bundler keeps
        // them all: for all it knows, loading one does something.
        compilations["main"].packageJson { customField("sideEffects", false) }
        browser {
            // The library is pure logic, so its tests run on Node.js and no browser has to be provisioned.
            testTask {
                enabled = false
            }
        }
        nodejs {
            testTask {
                useMocha {
                    // Mocha gives a test 2 s. The one that syncs three devices in every order takes half of one here,
                    // and more than 2 s on a busy runner of CI.
                    timeout = "30s"
                }
            }
        }
        binaries.library()
        useEsModules()
        generateTypeScriptDefinitions()
        compilerOptions {
            target = "es2020"
            // Copies the KDoc of exported declarations into the generated .d.mts as JSDoc.
            freeCompilerArgs.add("-Xexport-kdoc")
        }
    }
}

// Ship the hand-written package entry (aywabayan-core.mjs + aywabayan-core.d.mts) next to the compiled module in
// build/dist/js/productionLibrary.
tasks.withType<Copy>().matching { it.name.endsWith("ProductionLibraryDistribution") }.configureEach {
    val entryDir = layout.projectDirectory.dir("src/jsMain/entry").asFile
    from(entryDir)
    // Kotlin 2.5 writes the generated declarations twice: as aywabayan-core-kotlin.d.mts and, under the
    // project-derived name, as aywabayan-core.d.mts. Drop that copy; the package entry owns the name.
    eachFile {
        if (name == "aywabayan-core.d.mts" && !file.startsWith(entryDir)) exclude()
    }
}
