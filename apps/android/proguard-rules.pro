# R8 configuration of the release build, on top of proguard-android-optimize.txt.
#
# Room, the bundled SQLite driver, DataStore, kotlinx.serialization, Koin and Compose all ship their own
# consumer rules, and nothing in the app is looked up by name through reflection, so no -keep rule is
# needed here. Add one only together with the code that needs it.

# Keep file names and line numbers so that stack traces of release builds can be retraced.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
