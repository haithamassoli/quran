import org.gradle.accessors.dm.LibrariesForLibs

// Static analysis of the Kotlin sources: detekt with its default rules plus the overrides in
// config/detekt/detekt.yml, and the Compose rules (io.nlopez.compose.rules). Formatting is not detekt's
// job here: Spotless + ktlint owns it, so detekt's ktlint wrapper is not added.
//
// The plain `detekt` task runs on every module: it reads all Kotlin files under src/ (every source set and
// platform, iOS included, so it runs on Linux) without compiling anything. The per-source-set and type
// resolution tasks the plugin also registers (detektCommonMainSourceSet, detektMainJvm, ...) are not used.
//
// Findings that existed when detekt was introduced are listed in each module's detekt-baseline.xml and
// do not fail the build; new ones do. Regenerate a baseline after fixing old findings with
//     ./gradlew detektBaseline
plugins {
    id("dev.detekt")
}

val libs = the<LibrariesForLibs>()

detekt {
    // The default source folders are the Android/JVM ones (src/main/kotlin, ...), which KMP modules do not have.
    source.setFrom(layout.projectDirectory.dir("src"))
    buildUponDefaultConfig = true
    // The shared configuration, then the module's own overrides when it has a detekt.yml.
    config.setFrom(
        listOfNotNull(
            rootProject.layout.projectDirectory.file("config/detekt/detekt.yml"),
            layout.projectDirectory.file("detekt.yml").takeIf { it.asFile.isFile },
        ),
    )
    baseline = layout.projectDirectory.file("detekt-baseline.xml")
    parallel = true
}

dependencies {
    detektPlugins(libs.compose.rules.detekt)
}
