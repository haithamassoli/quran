import com.android.build.api.dsl.CompileSdkSpec
import org.gradle.accessors.dm.LibrariesForLibs

/** The app, benchmarks and shared libraries must compile against the same Android minor release. */
internal class AndroidSdk(
    libs: LibrariesForLibs,
) {
    private val android = libs.versions.android
    val min = android.minSdk.get().toInt()
    val target = android.targetSdk.get().toInt()

    val compile: CompileSdkSpec.() -> Unit = {
        val minor = android.compileSdkMinor.get().toInt()
        version = release(android.compileSdk.get().toInt()) { minorApiLevel = minor }
    }
}
