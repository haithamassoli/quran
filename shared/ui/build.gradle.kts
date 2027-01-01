import com.android.build.api.dsl.KotlinMultiplatformAndroidHostTestCompilation
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

plugins {
    id("aywabayan.kmp.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    android {
        // The trace sections of androidMain (designsystem/Performance.android.kt) call android.os.Trace, which the
        // host tests' android.jar only stubs: there those calls do nothing instead of throwing.
        compilations.withType<KotlinMultiplatformAndroidHostTestCompilation>().configureEach {
            isReturnDefaultValues = true
        }
    }

    // The framework Xcode links into apps/ios (`import Shared`).
    targets.withType<KotlinNativeTarget>().configureEach {
        binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    // An optimised test binary for timings (tools/perf/README.md): `iosSimulatorArm64Test` runs the debug one,
    // which Kotlin/Native does not optimise, `iosSimulatorArm64ReleaseTest` this one.
    iosSimulatorArm64 {
        binaries.test(listOf(NativeBuildType.RELEASE))
        testRuns.create("release") {
            setExecutionSourceFrom(binaries.getTest(NativeBuildType.RELEASE))
        }
    }

    compilerOptions {
        optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
        optIn.add("androidx.compose.material3.ExperimentalMaterial3ExpressiveApi")
    }

    sourceSets {
        commonMain.dependencies {
            api(projects.shared.data)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.androidx.lifecycle.runtime.compose)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.viewmodel.navigation3)
            implementation(libs.androidx.navigation3.ui)
            implementation(libs.kermit)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.kotlinx.datetime)
            implementation(libs.reorderable)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.browser)
            implementation(libs.androidx.core.ktx)
            // Google's sign-in sheet: the credential manager, its Google Play services half and Google's own request.
            implementation(libs.androidx.credentials)
            implementation(libs.androidx.credentials.play)
            implementation(libs.googleid)
            // Compose Multiplatform 1.13 delegates to Material 3 1.5 on Android. Keep iOS on the JetBrains build.
            implementation(libs.androidx.material3)
            implementation(libs.androidx.tracing)
            implementation(libs.androidx.window)
            implementation(libs.media3.exoplayer)
            implementation(libs.media3.exoplayer.hls)
            implementation(libs.media3.session)
            implementation(libs.play.app.update)
            implementation(libs.play.review)
            implementation(libs.tilawa.android)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}

// The iOS real-pack timing test (src/iosTest/kotlin/pack/LineMaskDecodeTiming.kt) finds the pack the way
// shared/data's JVM tests do: the QURAN_PACK_DIR environment variable names the quran-data folder,
// `-Paywabayan.packDir` names its parent, and the default is build/quran-pack of this checkout. `simctl spawn`
// passes a variable to the test process only with the SIMCTL_CHILD_ prefix, which it strips; the Kotlin plugin
// does not add it. When a pack was named explicitly, a missing one fails the test instead of skipping it.
val packDirectory = quranPackDirectory()
val packRequired = quranPackRequired()

// The Kotlin plugin makes every test run a part of `allTests` and `check`, the release one too. It links an
// optimised test binary (minutes) and runs every iOS test a second time, so it runs only when asked for by name;
// in `check` its link and test tasks are skipped.
tasks.configureEach {
    if (name == "iosSimulatorArm64ReleaseTest" || name == "linkReleaseTestIosSimulatorArm64") {
        // A local, so the configuration cache stores a boolean and not a reference to this script.
        val requested =
            project.gradle.startParameter.taskNames.any {
                it.substringAfterLast(':') == "iosSimulatorArm64ReleaseTest"
            }
        onlyIf("iosSimulatorArm64ReleaseTest was asked for by name") { requested }
    }
}

tasks.withType<KotlinNativeSimulatorTest>().configureEach {
    inputs.property("packDirectory", packDirectory)
    environment("SIMCTL_CHILD_QURAN_PACK_DIR", packDirectory.get())
    environment("SIMCTL_CHILD_AYWABAYAN_PACK_REQUIRED", packRequired.toString())
    // Labels the timing lines, so a debug number is never mistaken for a release one.
    environment("SIMCTL_CHILD_AYWABAYAN_TEST_BUILD", if (name.contains("Release")) "release" else "debug")
}

// The host tests read the same pack (src/androidHostTest/kotlin/study/TafsirSegmentTiming.kt). `*Timing` classes
// assert a wall-clock budget, which a busy machine or a shared CI runner can miss on correct code, so the
// correctness run leaves them out and `-Paywabayan.timing` runs them alone (tools/perf/README.md).
val timingOnly = providers.gradleProperty("aywabayan.timing").isPresent
tasks.withType<Test>().configureEach {
    if (name == "testAndroidHostTest") {
        inputs.property("packDirectory", packDirectory)
        inputs.property("packRequired", packRequired)
        // TilawaSdkTest compares the version of the iPhone's SDK with Android's.
        inputs.file(
            rootProject.layout.projectDirectory.file(
                "apps/ios/iosApp.xcodeproj/project.xcworkspace/xcshareddata/swiftpm/Package.resolved",
            ),
        )
        // It also reads the engine inside Android's, an asset of the library: those are not on the class path.
        val tilawaAssets =
            files(
                configurations.named("androidHostTestRuntimeClasspath").map { libraries ->
                    libraries.incoming
                        .artifactView {
                            componentFilter { (it as? ModuleComponentIdentifier)?.group == "dev.tilawa" }
                            attributes { attribute(Attribute.of("artifactType", String::class.java), "android-assets") }
                        }.files
                },
            )
        inputs.files(tilawaAssets)
        jvmArgumentProviders +=
            CommandLineArgumentProvider { listOf("-Daywabayan.tilawaAssets=${tilawaAssets.asPath}") }
        systemProperty("QURAN_PACK_DIR", packDirectory.get())
        systemProperty("aywabayan.packRequired", packRequired.toString())
        if (timingOnly) {
            filter.includeTestsMatching("*Timing")
            // A timing is a measurement, not a result to reuse: every run measures again.
            outputs.upToDateWhen { false }
        } else {
            filter.excludeTestsMatching("*Timing")
        }
    }
}

// The host tests have no Android context to open assets with, so Compose resources look them up on the classpath
// instead: give the tests the folder the Android library packs as assets. The prayer cities are such a file.
kotlin.sourceSets.named("androidHostTest") {
    // The Compose plugin registers that task after this script has run.
    resources.srcDir(provider { tasks.named("copyAndroidMainComposeResourcesToAndroidAssets") })
}

// On iOS the Compose plugin copies the resources next to one test executable only, and with the release one above
// it picks that one. The debug executable `iosSimulatorArm64Test` runs needs them as well: the prayer cities file.
val debugTestComposeResources =
    tasks.register<Copy>("copyComposeResourcesForDebugTestIosSimulatorArm64") {
        // The Compose plugin registers that task after this script has run.
        val copied = tasks.named<Copy>("copyTestComposeResourcesForIosSimulatorArm64")
        dependsOn(copied)
        from(copied.map { it.destinationDir })
        into(layout.buildDirectory.dir("bin/iosSimulatorArm64/debugTest/compose-resources"))
    }
tasks.withType<KotlinNativeSimulatorTest>().configureEach {
    if (name == "iosSimulatorArm64Test") dependsOn(debugTestComposeResources)
}
