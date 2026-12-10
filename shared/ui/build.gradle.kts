import com.android.build.api.dsl.KotlinMultiplatformAndroidHostTestCompilation
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    id("aywabayan.kmp.library")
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

    compilerOptions {
        optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
    }

    sourceSets {
        commonMain.dependencies {
            api(projects.shared.data)
            implementation(libs.androidx.lifecycle.runtime.compose)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.viewmodel.navigation3)
            implementation(libs.androidx.navigation3.ui)
            implementation(libs.kermit)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.kotlinx.serialization.core)
            implementation(libs.kotlinx.datetime)
            implementation(libs.reorderable)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.tracing)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
