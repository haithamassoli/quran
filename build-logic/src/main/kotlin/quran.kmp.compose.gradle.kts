import org.gradle.accessors.dm.LibrariesForLibs

plugins {
    id("quran.kmp.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

val libs = the<LibrariesForLibs>()

kotlin {
    android {
        // Compose Multiplatform resources are packaged as Android assets/resources.
        androidResources {
            enable = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            implementation(libs.compose.material3)
            implementation(libs.compose.components.resources)
        }
    }
}

compose.resources {
    // :shared:ui -> io.github.haithamassoli44.quran.ui.resources
    packageOfResClass = "io.github.haithamassoli44.quran.${project.name}.resources"
}
