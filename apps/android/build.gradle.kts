plugins {
    id("quran.android.application")
}

android {
    namespace = "io.github.haithamassoli44.quran"

    defaultConfig {
        applicationId = "io.github.haithamassoli44.quran"
        versionCode = 1
        versionName = "0.1.0"
    }

    androidResources {
        // The app is translated into these languages only; drop the other locales libraries ship.
        localeFilters += listOf("en", "ar")
    }
}

dependencies {
    implementation(projects.shared.ui)
    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.android)
}
