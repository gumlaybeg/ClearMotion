package app.clearmotion.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import app.clearmotion.audio.Voice
import app.clearmotion.model.Layer
import app.clearmotion.model.Scene
import app.clearmotion.model.XmlNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PreviewAudioEffectsRegressionTest {
    private fun makeLayer(t: Float = 0.5f): Layer = Layer(
        XmlNode(
            "shape",
            mapOf("id" to "1", "s" to ".rect", "fillType" to "color", "startTime" to "0", "endTime" to "2000"),
            listOf(
                XmlNode("property", mapOf("name" to "size", "type" to "vec2", "value" to "100,100")),
                XmlNode("fillColor", mapOf("value" to "#ffffffff")),
            ),
        ),
        t = t,
    )

    private fun fx(id: String, vararg props: Pair<String, String>): XmlNode = XmlNode(
        "effect",
        mapOf("id" to id, "hidden" to "false"),
        props.map { (k, v) -> XmlNode("property", mapOf("name" to k, "type" to "float", "value" to v)) },
    )

    @Test
    fun audioLayerIsNotSelectableOrBoundedInPreview() {
        val audio = Layer(
            XmlNode(
                "audio",
                mapOf("id" to "10", "src" to "content://test/song.mp3", "startTime" to "0", "endTime" to "5000"),
                listOf(XmlNode("transform", children = listOf(XmlNode("location", mapOf("value" to "500,500,0"))))),
            ),
        )
        val shape = Layer(
            XmlNode(
                "shape",
                mapOf("id" to "20", "s" to ".rect", "fillType" to "color", "startTime" to "0", "endTime" to "5000"),
                listOf(
                    XmlNode("transform", children = listOf(XmlNode("location", mapOf("value" to "500,500,0")))),
                    XmlNode("property", mapOf("name" to "size", "type" to "vec2", "value" to "120,120")),
                    XmlNode("fillColor", mapOf("value" to "#ffff0000")),
                ),
            ),
        )
        val audioOnlyScene = Scene.create("audio", 1000, 1000, 30, Color.BLACK).add(audio)
        val rAudio = SceneRenderer().apply { scene = audioOnlyScene }
        assertNull("Audio layerBounds must be null", rAudio.layerBounds(10L, 100.0))
        assertNull("Audio layerQuad must be null", rAudio.layerQuad(10L, 100.0))
        assertEquals("Audio hitTest must return 0", 0L, rAudio.hitTest(500f, 500f, 100.0))

        val mixedScene = audioOnlyScene.add(shape)
        val rMixed = SceneRenderer().apply { scene = mixedScene }
        assertNotNull(rMixed.layerBounds(20L, 100.0))
        assertNotNull(rMixed.layerQuad(20L, 100.0))
        assertEquals(20L, rMixed.hitTest(500f, 500f, 100.0))
    }

    @Test
    fun voiceHandlesReversedPlaybackWithoutCrashing() {
        val voice = Voice()
        voice.begin(pos0 = 10_000.0, step = -1.0, count = 256)
        assertTrue("Voice buffer size must be positive", voice.size > 0)
        for (i in 0 until voice.size) {
            voice.win[2 * i] = 0.25f
            voice.win[2 * i + 1] = -0.25f
        }
        val dst = FloatArray(256 * 2)
        voice.render(
            dst = dst,
            from = 0,
            count = 256,
            pos0 = 10_000.0,
            step = -1.0,
            g0 = 1f,
            g1 = 1f,
            quality = 1,
            clipMs0 = 100.0,
            dtMs = 0.02,
            clipLenMs = 1000.0,
        )
        assertTrue("Reversed render output must be finite", dst.all { it.isFinite() })
        assertTrue("Reversed render output must be non-zero", dst.any { abs(it) > 0.01f })
    }

    @Test
    fun boxBlurPreservesEdgeBrightnessWithoutDarkHalo() {
        val src = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888)
        Canvas(src).drawRect(20f, 20f, 60f, 60f, Paint().apply { color = Color.WHITE })
        val out = SoftwareEffects.applyRasterEffects(src, listOf(fx("absent.boxblur3", "strength" to "12")), makeLayer(), 0.0)
        // Check a blurred border pixel outside/near edge — with premultiplied blur RGB remains white, not gray/black halo.
        var checked = 0
        for (x in 16..24) {
            val p = out.getPixel(x, 40)
            if (Color.alpha(p) in 20..240) {
                checked++
                assertTrue("Dark halo detected at x=$x: ${Color.red(p)},${Color.green(p)},${Color.blue(p)}", Color.red(p) > 220 && Color.green(p) > 220 && Color.blue(p) > 220)
            }
        }
        assertTrue("Expected semi-transparent edge pixels", checked > 0)
        if (out !== src) out.recycle()
        src.recycle()
    }

    @Test
    fun directionalSpinZoomAndVortexBlursPreserveOpaqueAlpha() {
        val src = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(128, 128, 128))
        }
        val cases = listOf(
            fx("absent.directionalblur", "blurLength" to "12", "angle" to "0"),
            fx("absent.spinblur2", "angle" to "20"),
            fx("absent.zoomblur3", "strength" to "0.3"),
            fx("absent.moblurplus", "strength" to "1.0", "angle" to "30"),
            fx("absent.vortexblur", "BLUR" to "0.35"),
        )
        for (effect in cases) {
            val out = SoftwareEffects.applyRasterEffects(src, listOf(effect), makeLayer(), 0.0)
            val c = out.getPixel(50, 50)
            val id = effect["id"]
            assertTrue("$id dimmed alpha at center: ${Color.alpha(c)}", Color.alpha(c) >= 250)
            assertTrue("$id shifted brightness at center: ${Color.red(c)}", Color.red(c) in 115..142)
            if (out !== src) out.recycle()
        }
        src.recycle()
    }

    @Test
    fun chromaticBlursAreBalancedWithoutMagentaOrWhiteBlowout() {
        val src = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(128, 128, 128))
        }
        val cases = listOf(
            fx("absent.rgbmoblur", "strength" to "0.02", "angle" to "0"),
            fx("absent.smoothchromatic", "BLUR" to "0.3"),
            fx("absent.chromaticvortexblur", "strength" to "0.3"),
        )
        for (effect in cases) {
            val out = SoftwareEffects.applyRasterEffects(src, listOf(effect), makeLayer(), 0.0)
            val c = out.getPixel(50, 50)
            val r = Color.red(c)
            val g = Color.green(c)
            val b = Color.blue(c)
            val id = effect["id"]
            assertTrue("$id alpha too low: ${Color.alpha(c)}", Color.alpha(c) >= 250)
            assertTrue("$id blew out or darkened neutral gray: ($r,$g,$b)", r in 110..150 && g in 110..150 && b in 110..150)
            assertTrue("$id unbalanced RGB (magenta/green shift): ($r,$g,$b)", abs(r - g) <= 10 && abs(g - b) <= 10)
            if (out !== src) out.recycle()
        }
        src.recycle()
    }

    @Test
    fun fadeReachesFullTransparency() {
        val src = Bitmap.createBitmap(60, 60, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val out = SoftwareEffects.applyRasterEffects(src, listOf(fx("absent.fade", "inTime" to "0.5", "outTime" to "0.5")), makeLayer(t = 0f), 0.0)
        assertEquals("Fade at t=0 must reach alpha 0", 0, Color.alpha(out.getPixel(30, 30)))
        if (out !== src) out.recycle()
        src.recycle()
    }

    @Test
    fun halftoneCmykAndFourColorGradPreserveTransparentBorder() {
        val src = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        Canvas(src).drawRect(20f, 20f, 80f, 80f, Paint().apply { color = Color.rgb(60, 180, 220) })
        for (effect in listOf(fx("absent.halftonedotscmyk", "amount" to "100"), fx("absent.fourcolorgradient"))) {
            val out = SoftwareEffects.applyRasterEffects(src, listOf(effect), makeLayer(), 0.0)
            assertEquals("${effect["id"]} filled transparent corner", 0, Color.alpha(out.getPixel(2, 2)))
            assertTrue("${effect["id"]} emptied center", Color.alpha(out.getPixel(50, 50)) > 200)
            if (out !== src) out.recycle()
        }
        src.recycle()
    }

    @Test
    fun pixelSortOrdersByLuminance() {
        val src = Bitmap.createBitmap(20, 4, Bitmap.Config.ARGB_8888)
        val vals = intArrayOf(240, 120, 200, 90, 250, 160, 100, 220, 140, 180, 255, 110, 195, 130, 210, 170, 230, 105, 150, 245)
        for (y in 0 until 4) for (x in 0 until 20) {
            val v = vals[x]
            src.setPixel(x, y, Color.rgb(v, v, v))
        }
        val out = SoftwareEffects.applyRasterEffects(src, listOf(fx("absent.pixelsorter", "threshold" to "0.2")), makeLayer(), 0.0)
        var prevLum = -1
        for (x in 0 until 20) {
            val p = out.getPixel(x, 1)
            val lum = ((Color.red(p) * 77 + Color.green(p) * 150 + Color.blue(p) * 29) ushr 8)
            assertTrue("pixelSort out of order at x=$x: $lum < $prevLum", lum >= prevLum)
            prevLum = lum
        }
        if (out !== src) out.recycle()
        src.recycle()
    }

    @Test
    fun strokeColorKeepsInteriorAndAddsOutline() {
        val src = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888)
        Canvas(src).drawRect(20f, 20f, 60f, 60f, Paint().apply { color = Color.RED })
        val strokeFx = XmlNode(
            "effect",
            mapOf("id" to "absent.strokecolor", "hidden" to "false"),
            listOf(
                XmlNode("property", mapOf("name" to "color", "type" to "color", "value" to "#ff0000ff")),
                XmlNode("property", mapOf("name" to "width", "type" to "float", "value" to "4")),
            ),
        )
        val out = SoftwareEffects.applyRasterEffects(src, listOf(strokeFx), makeLayer(), 0.0)
        val center = out.getPixel(40, 40)
        val border = out.getPixel(18, 40)
        val corner = out.getPixel(2, 2)
        assertTrue("Interior must stay red: ${Integer.toHexString(center)}", Color.red(center) > 220 && Color.blue(center) < 30)
        assertTrue("Outline pixel outside shape must be blue: ${Integer.toHexString(border)}", Color.blue(border) > 220 && Color.alpha(border) > 220)
        assertEquals("Far corner must remain transparent", 0, Color.alpha(corner))
        if (out !== src) out.recycle()
        src.recycle()
    }

    @Test
    fun inBoundsVignetteDarkensShapeEdgesWithoutPaddingOffset() {
        val layer = Layer(
            XmlNode(
                "shape",
                mapOf("id" to "99", "s" to ".rect", "fillType" to "color", "startTime" to "0", "endTime" to "2000"),
                listOf(
                    XmlNode("transform", children = listOf(XmlNode("location", mapOf("value" to "200,200,0")))),
                    XmlNode("property", mapOf("name" to "size", "type" to "vec2", "value" to "100,100")),
                    XmlNode("fillColor", mapOf("value" to "#ffffffff")),
                    fx("absent.vignette", "amount" to "1.0", "radius" to "0.95", "softness" to "0.5", "roundness" to "1.0"),
                ),
            ),
        )
        val scene = Scene.create("vig", 400, 400, 30, Color.BLUE).add(layer)
        val renderer = SceneRenderer().apply { this.scene = scene }
        val bmp = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888)
        renderer.renderToCanvas(Canvas(bmp), 0.0, 1f, 0f, 0f, Color.BLUE, 0L, -1, null)

        val center = bmp.getPixel(200, 200)
        val shapeCorner = bmp.getPixel(104, 104)
        val outside = bmp.getPixel(90, 200)
        assertTrue("Shape center should remain bright: ${Color.red(center)}", Color.red(center) > 230)
        assertTrue("Shape corner should be strongly darkened by unpadded vignette: ${Color.red(shapeCorner)}", Color.red(shapeCorner) < 120)
        assertEquals("Pixel outside shape should remain background blue", Color.BLUE, outside)
        bmp.recycle()
    }
}
