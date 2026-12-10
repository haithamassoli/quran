import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsRootPlugin
import org.jetbrains.kotlin.gradle.targets.js.npm.NpmExtension

// Every third-party Gradle plugin is put on the build classpath once by `build-logic`, so modules apply
// plugins by id (without a version) and the versions live only in gradle/libs.versions.toml.
plugins {
    id("aywabayan.spotless")
}

// `build-logic` is an included build with its own Spotless setup: fold it into the root tasks.
listOf("spotlessCheck", "spotlessApply").forEach { taskName ->
    tasks.named(taskName) {
        dependsOn(gradle.includedBuild("build-logic").task(":$taskName"))
    }
}

// Keep the lock file of the Kotlin/JS npm tooling next to the other Gradle files instead of in a
// `kotlin-js-store` directory at the repository root, which belongs to the pnpm workspace.
plugins.withType<NodeJsRootPlugin> {
    extensions.configure<NpmExtension> {
        lockFileDirectory = layout.projectDirectory.dir("gradle/kotlin-js-store")
    }
}
