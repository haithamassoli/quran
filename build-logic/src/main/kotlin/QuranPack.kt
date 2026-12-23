import org.gradle.api.Project
import org.gradle.api.provider.Provider

private const val PACK_DIR_VARIABLE = "QURAN_PACK_DIR"
private const val PACK_DIR_PROPERTY = "aywabayan.packDir"

/**
 * The quran-data folder of the data pack the tests of the shared modules read: the QURAN_PACK_DIR environment
 * variable names it and wins, `-Paywabayan.packDir` names its parent, both relative to the root project, and the
 * default is build/quran-pack of this checkout. The app resolves the property itself (apps/android/build.gradle.kts):
 * the variable does not apply to the APK.
 */
fun Project.quranPackDirectory(): Provider<String> {
    val root = rootProject.layout.projectDirectory
    return providers
        .environmentVariable(PACK_DIR_VARIABLE)
        .map { root.dir(it).asFile.absolutePath }
        .orElse(
            providers
                .gradleProperty(PACK_DIR_PROPERTY)
                .map { root.dir(it) }
                .orElse(rootProject.layout.buildDirectory.dir("quran-pack"))
                .map { it.dir("quran-data").asFile.absolutePath },
        )
}

/** Whether a pack was named explicitly: a missing one then fails the pack tests instead of skipping them. */
fun Project.quranPackRequired(): Boolean =
    providers.environmentVariable(PACK_DIR_VARIABLE).isPresent ||
        providers.gradleProperty(PACK_DIR_PROPERTY).isPresent
