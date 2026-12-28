package app.clearmotion.effects

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import app.clearmotion.compat.ForeignEffectIds
import app.clearmotion.engine.SceneRenderer
import app.clearmotion.engine.SoftwareEffects
import app.clearmotion.model.Layer
import app.clearmotion.model.Scene
import app.clearmotion.model.XmlNode
import app.clearmotion.model.addEffect
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AllEffectsTest {
    private val pack = File("src/main/assets/effects")
    private val catalog = EffectCatalog.parse { File(pack, it).inputStream() }

    private fun createTestBitmap(size: Int = 120): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        // Transparent outer 14px border so glows, shadows, mattes, and blurs can act on alpha edges
        val innerLeft = 14f
        val innerTop = 14f
        val innerRight = size - 14f
        val innerBottom = size - 14f

        val grad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                innerLeft, innerTop, innerRight, innerBottom,
                intArrayOf(Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA),
                null,
                Shader.TileMode.CLAMP,
            )
        }
        c.drawRect(innerLeft, innerTop, innerRight, innerBottom, grad)

        // High-contrast blocks (red, dark gray, white, bright green)
        c.drawRect(22f, 22f, 48f, 48f, Paint().apply { color = Color.RED })
        c.drawRect(70f, 22f, 98f, 48f, Paint().apply { color = Color.rgb(18, 24, 38) })
        c.drawRect(22f, 70f, 48f, 98f, Paint().apply { color = Color.WHITE })
        c.drawRect(70f, 70f, 98f, 98f, Paint().apply { color = Color.rgb(0, 220, 120) })

        // Sharp diagonal stroke & label for edge/sharpen/glitch detection
        c.drawLine(
            18f, 60f, 102f, 60f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                strokeWidth = 4f
            },
        )
        c.drawCircle(
            60f, 60f, 16f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(255, 255, 200, 30)
            },
        )
        return bmp
    }

    private fun dummyLayer(): Layer = Layer(
        XmlNode(
            "shape",
            mapOf(
                "id" to "1001",
                "s" to ".rect",
                "fillType" to "color",
                "startTime" to "0",
                "endTime" to "2000",
            ),
            listOf(
                XmlNode("property", mapOf("name" to "size", "type" to "vec2", "value" to "100,100")),
                XmlNode("fillColor", mapOf("value" to "#ffff4433")),
            ),
        ),
    )

    private fun perturbEffect(def: EffectDefinition): XmlNode {
        val children = def.params.mapIndexed { idx, p ->
            val value = perturbParamValue(def.key, p, idx)
            XmlNode("property", mapOf("name" to p.id, "type" to p.type, "value" to value))
        }
        return XmlNode("effect", mapOf("id" to def.id, "hidden" to "false"), children)
    }

    private fun perturbParamValue(effectKey: String, p: EffectParam, idx: Int): String {
        val idLow = p.id.lowercase(Locale.US)
        when (p.kind) {
            "switch" -> return "true"
            "select" -> {
                val choices = p.choices.map { it.second }
                if (choices.size > 1) {
                    val alt = choices.firstOrNull { it != p.default }
                    if (alt != null) return alt
                }
                val cur = p.default.toIntOrNull() ?: 0
                return ((cur + 1) % 3).toString()
            }
            "color" -> {
                return when {
                    "old" in idLow -> "#ffff0000"
                    "new" in idLow -> "#ff00ffff"
                    "key" in idLow -> "#ffff0000"
                    "exclude" in idLow -> "#ff000000"
                    "shadow" in idLow -> "#ff1122aa"
                    "highlight" in idLow -> "#ffffdd44"
                    "color2" in idLow -> "#ff00e5ff"
                    else -> "#ff33aaff"
                }
            }
            "point" -> {
                val parts = p.default.split(',').mapNotNull { it.trim().toFloatOrNull() }
                val x0 = parts.getOrElse(0) { 0f }
                val y0 = parts.getOrElse(1) { 0f }
                val lo = p.min.takeIf { it > -1e6f } ?: -500f
                val hi = p.max.takeIf { it < 1e6f } ?: 500f
                val span = (hi - lo).coerceAtLeast(0.5f)
                val x = when {
                    "tl" == idLow && effectKey == "cornerpin4" -> 0.15f
                    "tl" == idLow -> 80f
                    absDiff(x0, 0f) < 1e-4f -> (x0 + span * 0.18f).coerceIn(lo, hi)
                    else -> (x0 + span * 0.12f).let { if (it > hi) lo + span * 0.25f else it }.coerceIn(lo, hi)
                }
                val y = when {
                    "tl" == idLow && effectKey == "cornerpin4" -> 0.85f
                    "tl" == idLow -> 65f
                    absDiff(y0, 0f) < 1e-4f -> (y0 + span * 0.15f).coerceIn(lo, hi)
                    else -> (y0 + span * 0.12f).let { if (it > hi) lo + span * 0.25f else it }.coerceIn(lo, hi)
                }
                return String.format(Locale.US, "%.4f,%.4f", x, y)
            }
            "xyz" -> {
                val lo = p.min.takeIf { it > -1e6f } ?: -5f
                val hi = p.max.takeIf { it < 1e6f } ?: 5f
                return when (effectKey) {
                    "colortune2" -> "0.30,1.60,0.20"
                    else -> {
                        val v = (0.35f).coerceIn(lo, hi)
                        String.format(Locale.US, "%.4f,%.4f,%.4f", v, (v * 0.7f).coerceIn(lo, hi), (v * 0.4f).coerceIn(lo, hi))
                    }
                }
            }
            "angle" -> {
                val defVal = p.default.toFloatOrNull() ?: 0f
                val lo = p.min.takeIf { it > -1e6f } ?: -360f
                val hi = p.max.takeIf { it < 1e6f } ?: 360f
                val target = if (absDiff(defVal, 0f) < 1f) 38f else (defVal + 45f)
                return String.format(Locale.US, "%.4f", target.coerceIn(lo, hi))
            }
            else -> {
                val defVal = p.default.toFloatOrNull() ?: 0f
                val lo = p.min.takeIf { it > -1e6f } ?: -1000f
                val hi = p.max.takeIf { it < 1e6f } ?: 1000f
                val cand: Float = when {
                    idLow == "start" -> 0.22f
                    idLow == "end" -> 0.65f
                    idLow == "progress" || idLow == "progresse" -> 0.50f
                    idLow == "stepspersecond" -> 2f
                    idLow == "letterspacing" -> 0.3f
                    idLow == "linespacing" -> 1.6f
                    "gamma" in idLow -> 1.85f
                    idLow == "posz" -> 1.35f
                    idLow == "posx" || idLow == "posy" -> 0.25f
                    idLow == "radius" -> 0.45f.coerceIn(lo, hi)
                    idLow == "scale" && absDiff(defVal, 1f) < 0.05f -> 1.6f
                    idLow == "multiplier" || idLow == "tune" -> 1.6f
                    idLow == "lutlevel" -> 1.0f
                    idLow == "alpha" -> if (defVal < 0.1f) 0.85f else 0.6f
                    idLow == "tolerance" -> 0.55f
                    idLow == "strength" || idLow == "amount" || idLow == "intensity" -> {
                        if (hi <= 2f) (hi * 0.6f).coerceAtLeast(0.35f)
                        else minOf(hi, maxOf(lo + 1f, if (defVal == 0f) (hi - lo) * 0.35f else defVal + (hi - lo) * 0.25f))
                    }
                    absDiff(defVal, 0f) < 1e-4f -> {
                        val stepVal = ((hi - lo) * 0.28f).coerceAtMost(25f).coerceAtLeast(p.step * 2f)
                        (lo.coerceAtLeast(0f) + stepVal)
                    }
                    else -> {
                        val delta = ((hi - lo) * 0.22f).coerceIn(p.step.coerceAtLeast(0.1f), 25f)
                        val up = defVal + delta
                        if (up <= hi) up else (defVal - delta).coerceAtLeast(lo)
                    }
                }
                return String.format(Locale.US, "%.4f", cand.coerceIn(lo, hi))
            }
        }
    }

    private fun absDiff(a: Float, b: Float) = kotlin.math.abs(a - b)

    private fun bitmapPixels(bmp: Bitmap): IntArray {
        val out = IntArray(bmp.width * bmp.height)
        bmp.getPixels(out, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        return out
    }

    @Test
    fun all264EffectsRenderAndProduceEffectWithoutCrashing() {
        assertEquals("Expected 264 effects in assets catalog", 264, catalog.definitions.size)

        val src = createTestBitmap(120)
        val srcPixels = bitmapPixels(src)
        val layer = dummyLayer()
        val failures = mutableListOf<String>()

        for (def in catalog.definitions) {
            val defaultFx = def.instance()
            val perturbedFx = perturbEffect(def)

            when (def.id) {
                "absent.swing2",
                "absent.oscillate3",
                "absent.vshake",
                "absent.vshakenew",
                "absent.objectevo" -> {
                    val d0 = SoftwareEffects.computeTransformDelta(listOf(defaultFx), 0.5f, 350.0)
                    val d1 = SoftwareEffects.computeTransformDelta(listOf(perturbedFx), 0.5f, 500.0)
                    val d2 = SoftwareEffects.computeTransformDelta(listOf(perturbedFx), 0.5f, 820.0)
                    val active = d1.dx != 0f || d1.dy != 0f || d1.dz != 0f || d1.dAngle != 0f ||
                        d2.dx != 0f || d2.dy != 0f || d2.dz != 0f || d2.dAngle != 0f || d0 != d1
                    if (!active) failures += "${def.id}: transform delta remained zero"
                }

                "absent.textprogress" -> {
                    val out = SoftwareEffects.applyTextProgress("Clear Motion", listOf(perturbedFx), 0.5f, 500.0, 2000f)
                    if (out == "Clear Motion") failures += "${def.id}: text progress did not modify text (got '$out')"
                }

                "absent.texttransform" -> {
                    val tt = SoftwareEffects.activeTextTransform(listOf(perturbedFx), 0.5f)
                    if (tt == null) failures += "${def.id}: activeTextTransform returned null"
                }

                "absent.textspacing" -> {
                    val baseScene = Scene.create("spacing", 400, 300, 30, Color.BLACK)
                        .add(
                            Layer(
                                XmlNode(
                                    "text",
                                    mapOf(
                                        "id" to "77",
                                        "startTime" to "0",
                                        "endTime" to "2000",
                                        "size" to "28",
                                        "wrapWidth" to "320",
                                    ),
                                    listOf(XmlNode("content", text = "Hello\nWorld")),
                                ),
                            ),
                        )
                    val fxScene = baseScene.update(77L) { it.addEffect(perturbedFx) }
                    val pBase = renderScenePixels(baseScene, 400, 300, 500.0)
                    val pFx = renderScenePixels(fxScene, 400, 300, 500.0)
                    if (pBase.contentEquals(pFx)) failures += "${def.id}: text spacing had no visible effect"
                }

                "absent.timequant" -> {
                    // Animated rectangle sliding linearly from x=60 to x=340 inside 400x200 canvas
                    val kf1 = XmlNode("kf", mapOf("t" to "0.0", "v" to "60,100,0"))
                    val kf2 = XmlNode("kf", mapOf("t" to "1.0", "v" to "340,100,0"))
                    val animLayer = Layer(
                        XmlNode(
                            "shape",
                            mapOf("id" to "88", "s" to ".rect", "fillType" to "color", "startTime" to "0", "endTime" to "2000"),
                            listOf(
                                XmlNode("transform", children = listOf(XmlNode("location", children = listOf(kf1, kf2)))),
                                XmlNode("property", mapOf("name" to "size", "type" to "vec2", "value" to "60,60")),
                                XmlNode("fillColor", mapOf("value" to "#ffffffff")),
                                perturbedFx,
                            ),
                        ),
                    )
                    val qScene = Scene.create("quant", 400, 200, 30, Color.BLACK).add(animLayer)
                    val pA = renderScenePixels(qScene, 400, 200, 50.0)
                    val pB = renderScenePixels(qScene, 400, 200, 220.0)
                    val pC = renderScenePixels(qScene, 400, 200, 700.0)
                    if (!pA.contentEquals(pB) || pA.contentEquals(pC)) {
                        failures += "${def.id}: time quantization did not hold step or advance across step"
                    }
                }

                else -> {
                    // 1) Verify default params do not crash
                    val defOut = runCatching {
                        SoftwareEffects.applyRasterEffects(src, listOf(defaultFx), layer, 500.0, 45f, 20f, 12f, 5f)
                    }.getOrElse { e ->
                        failures += "${def.id}: threw on default params: ${e.message}"
                        null
                    }
                    if (defOut != null && defOut !== src) defOut.recycle()

                    // 2) Verify perturbed params alter pixels cleanly
                    val out = runCatching {
                        SoftwareEffects.applyRasterEffects(src, listOf(perturbedFx), layer, 500.0, 45f, 20f, 12f, 5f)
                    }.getOrElse { e ->
                        failures += "${def.id}: threw on perturbed params: ${e.message}"
                        null
                    }
                    if (out != null) {
                        if (out.width != src.width || out.height != src.height) {
                            failures += "${def.id}: dimension mismatch ${out.width}x${out.height}"
                        } else {
                            val outPixels = bitmapPixels(out)
                            if (outPixels.contentEquals(srcPixels)) {
                                failures += "${def.id}: output identical to input"
                            }
                        }
                        if (out !== src) out.recycle()
                    }
                }
            }
        }

        src.recycle()
        assertTrue(
            "Failed effects (${failures.size}):\n${failures.joinToString("\n")}",
            failures.isEmpty(),
        )
    }

    @Test
    fun foreignEffectIdsResolveToCatalogDefinitions() {
        val knownIds = catalog.definitions.map { it.id }.toSet()
        for ((foreign, canonical) in ForeignEffectIds.ids) {
            assertTrue("Foreign effect $foreign -> $canonical missing from catalog", canonical in knownIds)
            assertNotNull("Catalog.find($foreign) failed", catalog.find(foreign))
        }
    }

    @Test
    fun largeShapeWithRasterEffectRendersWithoutRightBottomClipping() {
        val shape = Layer(
            XmlNode(
                "shape",
                mapOf("id" to "501", "s" to ".rect", "fillType" to "color", "startTime" to "0", "endTime" to "2000"),
                listOf(
                    XmlNode("transform", children = listOf(XmlNode("location", mapOf("value" to "0,0,0")))),
                    XmlNode("property", mapOf("name" to "size", "type" to "vec2", "value" to "1500,820")),
                    XmlNode("fillColor", mapOf("value" to "#ff22ddaa")),
                    catalog.find("absent.boxblur3")!!.instance(),
                ),
            ),
        )
        val scene = Scene.create("large", 1600, 900, 30, Color.BLACK).add(shape)
        val renderer = SceneRenderer().apply { this.scene = scene }
        val target = Bitmap.createBitmap(1600, 900, Bitmap.Config.ARGB_8888)
        renderer.renderToCanvas(Canvas(target), 0.0, 1f, 0f, 0f, Color.BLACK, 0L, -1, null)

        // Bottom-right interior of the 1500x820 centered rect spans up to x=1550, y=860.
        // Before the renderScale fix, everything past 1024px from top-left was clipped off!
        val bottomRightPixel = target.getPixel(1480, 800)
        assertFalse("Large raster-effect layer clipped on bottom-right", bottomRightPixel == Color.BLACK)
        target.recycle()
    }

    private fun renderScenePixels(scene: Scene, w: Int, h: Int, timeMs: Double): IntArray {
        val renderer = SceneRenderer().apply { this.scene = scene }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        renderer.renderToCanvas(Canvas(bmp), timeMs, 1f, 0f, 0f, Color.BLACK, 0L, -1, null)
        val px = bitmapPixels(bmp)
        bmp.recycle()
        return px
    }
}
