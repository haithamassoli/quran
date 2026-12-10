import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    `kotlin-dsl`
    alias(libs.plugins.spotless)
}

kotlin {
    jvmToolchain(21)
}

// `kotlin-dsl` compiles with Gradle's embedded Kotlin, which rejects the metadata of the newer Kotlin
// Gradle plugin the convention plugins are written against; skip that check.
tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        freeCompilerArgs.add("-Xskip-metadata-version-check")
    }
}

/** Maven coordinates of the marker artifact of a plugin declared in the version catalog. */
fun plugin(plugin: Provider<PluginDependency>): Provider<String> =
    plugin.map { "${it.pluginId}:${it.pluginId}.gradle.plugin:${it.version}" }

dependencies {
    implementation(plugin(libs.plugins.androidApplication))
    implementation(plugin(libs.plugins.androidKotlinMultiplatformLibrary))
    implementation(plugin(libs.plugins.baselineprofile))
    implementation(plugin(libs.plugins.composeCompiler))
    implementation(plugin(libs.plugins.composeMultiplatform))
    implementation(plugin(libs.plugins.detekt))
    implementation(plugin(libs.plugins.kotlinMultiplatform))
    implementation(plugin(libs.plugins.kotlinSerialization))
    implementation(plugin(libs.plugins.ksp))
    implementation(plugin(libs.plugins.room))
    implementation(plugin(libs.plugins.spotless))

    // Exposes the generated version catalog accessors (`the<LibrariesForLibs>()`) to the convention plugins.
    implementation(files(libs.javaClass.superclass.protectionDomain.codeSource.location))
}

spotless {
    val ktlintVersion = libs.versions.ktlint.get()
    kotlin {
        target("src/**/*.kt")
        ktlint(ktlintVersion)
    }
    kotlinGradle {
        target("*.gradle.kts", "src/**/*.gradle.kts")
        ktlint(ktlintVersion)
    }
}
