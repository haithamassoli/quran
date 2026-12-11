import org.gradle.accessors.dm.LibrariesForLibs
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    // Android Lint for the androidMain (and jvm) sources; see AndroidLint.kt.
    id("com.android.lint")
    id("aywabayan.spotless")
    id("aywabayan.detekt")
}

val libs = the<LibrariesForLibs>()

kotlin {
    jvmToolchain(21)

    // Android and iOS are the targets every shared module has; modules add `jvm()` / `js {}` themselves.
    android {
        // :shared:core -> com.haithamassoli.aywabayan.core
        namespace = "com.haithamassoli.aywabayan." + project.name
        compileSdk {
            version =
                release(
                    libs.versions.android.compileSdk
                        .get()
                        .toInt(),
                ) {
                    minorApiLevel =
                        libs.versions.android.compileSdkMinor
                            .get()
                            .toInt()
                }
        }
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()

        lint {
            quranDefaults(layout.projectDirectory, rootProject.layout.projectDirectory)
        }

        // Runs commonTest on the host JVM against the Android variant (`testAndroidHostTest`).
        withHostTest {}
    }

    iosArm64()
    iosSimulatorArm64()

    compilerOptions {
        // expect/actual classes are Beta; the modules use them deliberately.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

// The androidMain sources are linted with the Android target's settings, the jvm ones with the plugin's. Each
// has its own baseline: updateLintBaseline writes both, and one shared file would keep only the last write.
lint {
    quranDefaults(layout.projectDirectory, rootProject.layout.projectDirectory, baselineName = "lint-baseline-jvm.xml")
}

// The simulator the iOS test tasks run on. `-Paywabayan.ios.simulator=<device name or UDID>` picks one that the
// Kotlin plugin boots for the run (`simctl spawn --standalone`); without it the plugin picks a default device.
// On a machine with a shared simulator pool (SimPilot), lease one and pass its UDID as
// `-Paywabayan.iosTestDevice=<UDID>` instead: the tests then run on that already booted simulator, and Gradle
// never boots or shuts one down itself.
val iosSimulator = providers.gradleProperty("aywabayan.ios.simulator").orNull
val iosTestDevice = providers.gradleProperty("aywabayan.iosTestDevice").orNull
tasks.withType<KotlinNativeSimulatorTest>().configureEach {
    if (iosTestDevice != null) {
        device.set(iosTestDevice)
        standalone.set(false)
    } else if (iosSimulator != null) {
        device.set(iosSimulator)
    }
}
