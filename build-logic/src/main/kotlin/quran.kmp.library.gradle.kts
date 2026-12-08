import org.gradle.accessors.dm.LibrariesForLibs
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("quran.spotless")
}

val libs = the<LibrariesForLibs>()

kotlin {
    jvmToolchain(21)

    // Android and iOS are the targets every shared module has; modules add `jvm()` / `js {}` themselves.
    android {
        // :shared:core -> io.github.haithamassoli44.quran.core
        namespace = "io.github.haithamassoli44.quran." + project.name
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

// The simulator `iosSimulatorArm64Test` runs on. Machines with a shared simulator pool pass
// `-Pquran.ios.simulator=<device name or UDID>`; without it the Kotlin plugin picks a default device.
val iosSimulator = providers.gradleProperty("quran.ios.simulator").orNull
tasks.withType<KotlinNativeSimulatorTest>().configureEach {
    if (iosSimulator != null) device.set(iosSimulator)
}
