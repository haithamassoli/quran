import org.gradle.accessors.dm.LibrariesForLibs

plugins {
    id("com.diffplug.spotless")
}

val ktlintVersion = the<LibrariesForLibs>().versions.ktlint.get()

// Independent of any .editorconfig, so the Kotlin style is the same in every checkout and tool.
val ktlintOverrides =
    mapOf(
        "ktlint_code_style" to "ktlint_official",
        "max_line_length" to "120",
        // @Composable functions are PascalCase by convention.
        "ktlint_function_naming_ignore_when_annotated_with" to "Composable",
        // Off unless named: ktlint leaves unused imports to the IDE otherwise.
        "ktlint_standard_no-unused-imports" to "enabled",
    )

spotless {
    kotlin {
        target("src/**/*.kt")
        ktlint(ktlintVersion).editorConfigOverride(ktlintOverrides)
    }
    kotlinGradle {
        target("*.gradle.kts")
        ktlint(ktlintVersion).editorConfigOverride(ktlintOverrides)
    }
}
