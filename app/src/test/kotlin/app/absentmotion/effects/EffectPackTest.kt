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
            "absent.2dtunnel", "absent.aurora", "absent.badsignal", "absent.bbmaker",
            "absent.blocknoise2", "absent.boxblur3", "absent.boxblurplus", "absent.brushsketch",
            "absent.bubble", "absent.burningwipe", "absent.channelmap", "absent.channelmaphsv",
            "absent.chromabbr", "absent.cleancrt", "absent.clouds3", "absent.colorgrid",
            "absent.colorhot", "absent.colortune2", "absent.constellation", "absent.contour",
            "absent.contourgrad", "absent.cornerpin3", "absent.cornerpin4", "absent.crossglitch",
            "absent.curl", "absent.darkglow", "absent.deepglow2", "absent.denoise",
            "absent.displacemap3", "absent.displacemaprad", "absent.dna", "absent.dotsfield",
            "absent.drowned", "absent.eclipse", "absent.edgeglow", "absent.edgeline",
            "absent.fade", "absent.feather", "absent.fencingwire", "absent.findedges",
            "absent.fourcolorgradient", "absent.fractaltexture", "absent.fractalwarp4", "absent.freepalette",
            "absent.frostednew", "absent.gaussianblurplus", "absent.glintx", "absent.glitchlines",
            "absent.glitchpixel", "absent.glitchrand", "absent.glitchvhs", "absent.glowtunnels",
            "absent.gradientoverlay2", "absent.grid", "absent.grid2", "absent.halftonedotscmyk",
            "absent.hdr", "absent.hexagonblur", "absent.hexshift", "absent.highlightshadow",
            "absent.hightechtunnel", "absent.irridescence2", "absent.isoline", "absent.lensblurobs",
            "absent.lensd", "absent.lightningflash", "absent.lightsaber", "absent.line",
            "absent.longshadow2", "absent.lutreader", "absent.maskblur", "absent.matrixcode",
            "absent.mattechoke", "absent.meltings", "absent.metaltexture", "absent.moblurplus",
            "absent.money", "absent.mosaic", "absent.mtint", "absent.newcolorgrid",
            "absent.newdithering", "absent.newfireworks", "absent.newoffsetglitch", "absent.newsharpen",
            "absent.newtrails", "absent.noisefade", "absent.opticcompesation", "absent.paperburn",
            "absent.path", "absent.pinchbulgeinside", "absent.pixelsorter", "absent.polar",
            "absent.puddle", "absent.qualityfixer", "absent.radial", "absent.radialshadow2",
            "absent.radialwipe", "absent.raindropsfloor", "absent.rainyfalls", "absent.rays",
            "absent.replacecolor", "absent.rgbglitch", "absent.rgbmoblur", "absent.rgbsep",
            "absent.rgbsepnew", "absent.ribbon", "absent.satvib", "absent.scatter",
            "absent.sharpenv3", "absent.simplestars2", "absent.smokeparticle", "absent.smoothchromatic",
            "absent.smoothedges", "absent.smoothspeedlines", "absent.snowreal", "absent.softglow",
            "absent.spectralmap", "absent.spillcleanup", "absent.star", "absent.starburst",
            "absent.starstreak", "absent.stripes", "absent.swirl4", "absent.synthwave",
            "absent.threetones", "absent.tilerotate2", "absent.tileshift2", "absent.tonecurve",
            "absent.trails", "absent.transform", "absent.tvanalogue", "absent.volumetricclouds",
            "absent.vortexblur", "absent.vrcombined", "absent.vrcombinednew", "absent.vrplayer",
            "absent.warpdist", "absent.warptexture", "absent.watereflection", "absent.waterwave",
            "absent.wingsline", "absent.wipe2new", "absent.zoomblur3",
        )
    }
}
