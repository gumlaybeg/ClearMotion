package app.absentmotion.effects

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EffectPackTest {
    private val pack = File("src/main/assets/effects")
    private val catalog = EffectCatalog.parse { File(pack, it).inputStream() }

    @Test fun everyEffectFileIsListedAndLoads() {
        assertNull(catalog.message)
        val index = JSONArray(File(pack, "index.json").readText()).let { a -> List(a.length()) { a.getString(it) } }
        val files = pack.listFiles()!!.filter { it.extension == "json" && it.name != "index.json" }.map { it.nameWithoutExtension }
        assertEquals("index.json and the effect files", files.sorted(), index.sorted())
        assertEquals("ids are unique", index.size, index.toSet().size)
        assertEquals("every listed effect parses", index, catalog.definitions.map { it.key })
        assertTrue(catalog.definitions.all { it.id == "absent.${it.key}" && it.category in EffectCatalog.Categories })
    }

    @Test fun shadersDeclareTheContractAndOneUniformPerParam() {
        val declared = Regex("""(layout\s*\(\s*color\s*\)\s*)?uniform\s+(\w+)\s+(\w+)\s*;""")
        for (effect in catalog.definitions) {
            if (effect.native) {
                assertTrue("${effect.key} is not a built-in", effect.id in BUILT_IN_NATIVE_IDS)
                assertNull(effect.sksl)
                continue
            }
            val uniforms = declared.findAll(effect.sksl!!).associate { it.groupValues[3] to (it.groupValues[2] to it.groupValues[1].isNotEmpty()) }
            val expected = mapOf("image" to ("shader" to false), "size" to ("float2" to false), "time" to ("float" to false)) +
                effect.params.associate { p ->
                    p.id to when (p.kind) { "point" -> "float2" to false; "color" -> "half4" to true; else -> "float" to false }
                }
            assertEquals(effect.key, expected, uniforms)
            assertTrue(effect.key, Regex("""half4\s+main\s*\(\s*float2\s+\w+\s*\)""").containsMatchIn(effect.sksl))
        }
    }

    @Test fun defaultsLieWithinTheirRange() {
        for (effect in catalog.definitions) for (p in effect.params) {
            if (p.kind !in setOf("float", "angle", "point")) continue
            assertTrue("${effect.key}.${p.id}", p.min <= p.max && p.step > 0)
            p.default.split(',').forEach {
                assertTrue("${effect.key}.${p.id} = ${p.default}", it.toFloat() in p.min..p.max)
            }
        }
    }

    @Test fun anInstanceHoldsEveryValueAtItsDefault() {
        val effect = catalog.definitions.first { it.params.isNotEmpty() }
        val node = effect.instance()
        assertEquals(effect.id, node["id"])
        assertEquals(effect.params.map { Triple(it.id, it.type, it.default) }, node.children.map { Triple(it["name"], it["type"], it["value"]) })
    }

    @Test fun everyEffectHasAThumbnailOnceTheyAreMade() {
        if (!File(pack, "thumb").isDirectory) return
        for (effect in catalog.definitions) assertTrue(effect.thumbnail, File(pack, effect.thumbnail).isFile)
    }

    companion object {
        val BUILT_IN_NATIVE_IDS = setOf(
            "absent.blur", "absent.glow", "absent.solid", "absent.motionblur",
            "absent.textprogress", "absent.texttransform", "absent.textspacing",
            "absent.swing2", "absent.stretchsegment", "absent.spinblur2",
            "absent.pixelate2", "absent.pinchbulge2", "absent.oscillate3",
            "absent.motionblur4", "absent.halftonedots", "absent.gaussianblur",
            "absent.2dtunnelv2", "absent.3dmeteor", "absent.audiovis", "absent.bendwarp",
            "absent.bokehparralax", "absent.cartoon", "absent.chromaticvortexblur",
            "absent.cloud2d", "absent.contourstrips", "absent.cosmicycles",
            "absent.creatormap", "absent.dith", "absent.dots2", "absent.energybeam",
            "absent.fake3d", "absent.featherfalls", "absent.fingerprint", "absent.fireworks",
            "absent.flame", "absent.floorgrid", "absent.fuji", "absent.galaxy",
            "absent.glinty", "absent.glitchscatter", "absent.glowribbon", "absent.hardglitch",
            "absent.hexagonlens", "absent.innerblur", "absent.isolinev2", "absent.jellycubes",
            "absent.lightglow", "absent.lighting", "absent.lightspeed", "absent.linescape",
            "absent.longshadow2new", "absent.mattefringe", "absent.meteor", "absent.objectevo",
            "absent.particle3d", "absent.particlev2", "absent.partx", "absent.pixelexplosion",
            "absent.rainbowflares", "absent.refractionwarp", "absent.repeat", "absent.rgbgamma",
            "absent.rockfield", "absent.seascape", "absent.shadedlight", "absent.simplegrid",
            "absent.snow", "absent.sparkfire", "absent.starconstan", "absent.streaks",
            "absent.streaksspin", "absent.streakszoom", "absent.strokecolor", "absent.textureflux",
            "absent.timequant", "absent.vcr", "absent.vfx1", "absent.vhsnoise",
            "absent.vhstape", "absent.voronoi2", "absent.voronoi3", "absent.vshake",
            "absent.vshakenew", "absent.wavewarp2", "absent.innerglow",
        )
    }
}
