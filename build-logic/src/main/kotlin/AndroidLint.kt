import com.android.build.api.dsl.Lint
import org.gradle.api.file.Directory

/**
 * The Android Lint settings of every module: the app (`android { lint {} }`) and the multiplatform libraries, whose
 * androidMain sources follow the Android target's `lint {}` and whose jvm sources follow the one of the
 * `com.android.lint` plugin.
 *
 * Warnings fail the build like errors. Findings listed in the module's baseline (lint-baseline.xml, and
 * lint-baseline-jvm.xml for the jvm sources of a multiplatform module) are reported as
 * "filtered by baseline" instead of failing it. The baselines are empty: the findings Lint had when it was
 * introduced were fixed. They are there for checks that a new AGP version adds: fix what it finds, or record
 * it with `./gradlew updateLintBaseline` and fix it later.
 */
internal fun Lint.quranDefaults(
    projectDirectory: Directory,
    rootDirectory: Directory,
    baselineName: String = "lint-baseline.xml",
) {
    lintConfig = rootDirectory.file("config/lint/lint.xml").asFile
    baseline = projectDirectory.file(baselineName).asFile
    warningsAsErrors = true
    // Every module is linted on its own, against its own baseline; the app does not lint the shared modules again.
    checkDependencies = false
    // Dependency and SDK freshness is Renovate's job (renovate.json); as Lint warnings these would fail the
    // build on the day a new version comes out, without any change in this repository.
    disable +=
        setOf(
            "AndroidGradlePluginVersion",
            "GradleDependency",
            "NewerVersionAvailable",
            "OldTargetApi",
        )
}
