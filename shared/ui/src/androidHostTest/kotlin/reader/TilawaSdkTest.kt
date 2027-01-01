package com.haithamassoli.aywabayan.ui.reader

import com.haithamassoli.aywabayan.data.recitation.TILAWA_MODEL
import dev.tilawa.Tilawa
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * We put the model where the SDK looks for it ([TILAWA_MODEL]), and the SDK offers neither the name nor the folder.
 * When a new version fails here, the app still works, but downloads the model twice: read there what it asks for now
 * (docs/operations/recitation-models.md).
 */
class TilawaSdkTest {
    @Test
    fun theSdkAsksForTheModelWeDownload() {
        // The same file in the SDK of both phones. The build script names the folder of the assets.
        val assets = assertNotNull(System.getProperty("aywabayan.tilawaAssets"))
        val engine = File(assets, "tilawa/tilawa-embedded.js").readText()
        assertContains(engine, Regex("""DEFAULTS = Object\.freeze\(\{[^}]*?models: "v3""""))
        val registry = engine.substringAfter("var models_v3_default = {", "")
        val lite = assertNotNull(LITE.find(registry), "The registry is no longer where this test looks for it")
        val (id, version, base, bytes, sha256) = lite.destructured
        assertContains(engine, "tierKey = (t) => `\${t.id}@\${t.version}/\${t.manifest.file}`")
        assertEquals(
            listOf("${base}model.onnx", "$id@$version/model.onnx", bytes, sha256),
            listOf(TILAWA_MODEL.path, TILAWA_MODEL.key, TILAWA_MODEL.bytes.toString(), TILAWA_MODEL.sha256),
        )
    }

    @Test
    fun theAndroidSdkKeepsItsFilesWhereWePutTheModel() {
        // A class file has the length of a string before it, which tells the folder from the names that begin like it.
        val file = assertNotNull(Tilawa::class.java.getResourceAsStream("Tilawa\$Companion.class"))
        val create = file.use { it.readBytes() }.decodeToString()
        assertContains(create, "getNoBackupFilesDir")
        assertContains(create, "${Char(TILAWA_FOLDER.length)}$TILAWA_FOLDER")
    }

    @Test
    fun theIphoneHasTheSameVersion() {
        val pins = File("../../apps/ios/iosApp.xcodeproj/project.xcworkspace/xcshareddata/swiftpm/Package.resolved")
        val catalog = File("../../gradle/libs.versions.toml").readText()
        val android = assertNotNull(Regex("""(?m)^tilawa = "([^"]+)"""").find(catalog)).groupValues[1]
        val ios = pins.readText().substringAfter(""""identity" : "tilawa"""").substringAfter(""""version" : """")
        assertEquals(android, ios.substringBefore('"'))
    }

    private companion object {
        val LITE =
            Regex(
                """^\s+schema: 1,\s+tiers: \[\s+\{\s+tier: "lite",\s+id: "([^"]+)",\s+version: "([^"]+)",""" +
                    """\s+base: "([^"]+)",\s+bytes: (\d+),\s+sha256: "([^"]+)"""",
            )
    }
}
