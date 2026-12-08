plugins {
    id("quran.kmp.library")
    id("com.google.devtools.ksp")
    id("androidx.room3")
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
