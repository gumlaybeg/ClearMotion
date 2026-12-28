package app.clearmotion.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import app.clearmotion.model.XmlNode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal object TryaEffects {
    private fun f(fx: XmlNode, name: String, t: Float, def: Float): Float = SoftwareEffects.propFloat(fx, name, t, def)
    private fun v2(fx: XmlNode, name: String, t: Float, dx: Float, dy: Float): Pair<Float, Float> = SoftwareEffects.propVec2(fx, name, t, dx, dy)
    private fun b(fx: XmlNode, name: String, t: Float, def: Boolean): Boolean = SoftwareEffects.propBool(fx, name, t, def)
    private fun col(fx: XmlNode, name: String, t: Float, def: Int): Int = SoftwareEffects.propColor(fx, name, t, def)
    private fun i(fx: XmlNode, name: String, t: Float, def: Int): Int = SoftwareEffects.propInt(fx, name, t, def)

    fun apply(id: String, src: Bitmap, fx: XmlNode, t: Float, timeMs: Double): Bitmap? {
        val time = (timeMs / 1000.0).toFloat()
        return when (id) {
            // --- Blur family ---
            "absent.boxblur3", "absent.boxblurplus", "absent.gaussianblurplus",
            "absent.hexagonblur", "absent.lensblurobs", "absent.maskblur", "absent.denoise" -> {
                val s = when (id) {
                    "absent.hexagonblur" -> f(fx, "STRENGTH", t, 50f) * 0.004f
                    "absent.lensblurobs" -> f(fx, "RADIUS", t, 1f) * 0.14f
                    "absent.denoise" -> max(f(fx, "strength", t, 0f), f(fx, "PIXEL_MULTIPLIER", t, 1.5f) * 0.035f)
                    else -> f(fx, "strength", t, f(fx, "radius", t, 0.15f))
                }
                val r = (s * min(src.width, src.height) * 0.08f).roundToInt().coerceIn(0, 28)
                val passes = if (id == "absent.gaussianblurplus" || id == "absent.lensblurobs") 3 else 2
                if (id == "absent.maskblur") maskBlur(src, r) else SoftwareEffects.boxBlurPublic(src, r, passes)
            }
            "absent.frostednew" -> frostedGlass(src, f(fx, "iter", t, f(fx, "strength", t, 5f)) * 2.2f, time)
            "absent.zoomblur3" -> zoomBlur(src, fx, t)
            "absent.moblurplus" -> directionalMix(src, f(fx, "tune", t, f(fx, "strength", t, 1f)) * 12f, f(fx, "angle", t, 0f), false)
            "absent.rgbmoblur" -> directionalMix(src, (f(fx, "strength", t, 0.01f) * 600f).coerceIn(2f, 24f), f(fx, "angle", t, 0f), true)
            "absent.vortexblur" -> vortexBlur(src, fx, t, false)
            "absent.smoothchromatic" -> vortexBlur(src, fx, t, true)
            "absent.mosaic" -> mosaic(src, f(fx, "size", t, f(fx, "blockSize", t, 10f)))
            "absent.newsharpen" -> sharpen(src, f(fx, "strength", t, 0.15f) * 4f + (f(fx, "brig", t, 1f) - 1f) * 0.5f)
            "absent.sharpenv3" -> sharpen(src, f(fx, "sharpness", t, 1f))
            "absent.qualityfixer" -> sharpen(src, 0.65f)
            "absent.hdr" -> sharpen(src, f(fx, "strength", t, 0.2f) * 2f + f(fx, "exposure", t, 0.75f) * 0.35f)
            "absent.opticcompesation" -> {
                val k = (f(fx, "fov", t, 0f) + f(fx, "distortion", t, 0f) + f(fx, "strength", t, 0.01f) * 25f).coerceIn(-1f, 1.5f)
                val opt = opticComp(src, k)
                val sep = f(fx, "separation", t, 0.1f) * 40f
                if (abs(sep) > 0.5f) rgbSeparate(opt, sep, 0f).also { if (opt !== src) opt.recycle() } else opt
            }

            // --- Color family ---
            "absent.channelmap" -> channelMapRgb(src, fx, t)
            "absent.channelmaphsv" -> channelMapHsv(src, fx, t)
            "absent.chromabbr" -> rgbSeparate(src, f(fx, "amp", t, -0.15f) * -60f + f(fx, "rgbsplit", t, 0f) * 25f, 0f)
            "absent.rgbsep" -> {
                val raw = f(fx, "strength", t, 0.15f)
                val px = if (abs(raw) <= 2.5f) raw * min(src.width, src.height) * 0.08f else raw
                rgbSeparate(src, px, f(fx, "angle", t, 0f))
            }
            "absent.rgbsepnew" -> {
                val raw = f(fx, "strengthh", t, 0.15f) + f(fx, "strength", t, 0f)
                val px = if (abs(raw) <= 2.5f) raw * min(src.width, src.height) * 0.08f else raw
                rgbSeparate(src, px, f(fx, "angle", t, 0f))
            }
            "absent.lensd" -> {
                val amp = f(fx, "amp", t, -0.15f)
                val abMax = f(fx, "aberrationMax", t, 1.2f)
                val warped = opticComp(src, amp * 1.4f)
                rgbSeparate(warped, abMax * 5f, 0f).also { if (warped !== src) warped.recycle() }
            }
            "absent.satvib" -> saturationVibrance(src, f(fx, "saturation", t, 0f), f(fx, "vib", t, 1f))
            "absent.highlightshadow" -> highlightShadow(src, f(fx, "highlights", t, 1f), f(fx, "shadows", t, 1f))
            "absent.threetones" -> threeTones(src, col(fx, "color1", t, 0xFF0000FF.toInt()), col(fx, "color2", t, 0xFFFF0000.toInt()), col(fx, "color3", t, 0xFF00FF00.toInt()), f(fx, "alphab", t, 1f))
            "absent.fourcolorgradient" -> fourColorGrad(src, fx, t)
            "absent.gradientoverlay2" -> gradientOverlay(src, fx, t)
            "absent.spectralmap" -> spectralMap(src, f(fx, "phase", t, 0f))
            "absent.replacecolor" -> replaceColor(
                src,
                col(fx, "oldcolor", t, col(fx, "fromColor", t, 0xFFFF0000.toInt())),
                col(fx, "newcolor", t, col(fx, "toColor", t, 0xFF0000FF.toInt())),
                f(fx, "threshold", t, 0.25f),
            )
            "absent.colorhot" -> colorHot(src, fx, t)
            "absent.mtint" -> mTint(src, fx, t)
            "absent.colortune2" -> colorTune2(src, fx, t)
            "absent.tonecurve" -> toneCurve(src, fx, t)
            "absent.lutreader" -> lutGrade(src, fx, t)
            "absent.softglow", "absent.deepglow2", "absent.darkglow" ->
                glowVariant(src, fx, t, dark = id == "absent.darkglow")
            "absent.longshadow2", "absent.radialshadow2" -> longShadow(src, fx, t)
            "absent.rays", "absent.starstreak" -> lightRays(src, fx, t)
            "absent.newdithering" -> dither(src, f(fx, "alpha", t, 1f) * 0.5f)
            "absent.money" -> posterizeTint(src, 0xFF22AA55.toInt(), 4)
            "absent.freepalette" -> freePalette(src, fx, t)

            // --- Opacity & Matte ---
            "absent.fade" -> applyFade(src, t, f(fx, "inTime", t, 0.5f), f(fx, "outTime", t, 0.5f))
            "absent.feather" -> applyFeather(src, f(fx, "strength", t, 0.15f))
            "absent.wipe2new", "absent.burningwipe" -> linearWipe(src, fx, t, burn = id == "absent.burningwipe")
            "absent.radialwipe" -> radialWipe(src, fx, t)
            "absent.mattechoke" -> matteChoke(src, f(fx, "choke", t, 5f), b(fx, "invert", t, false))
            "absent.smoothedges" -> applyFeather(src, f(fx, "strength", t, 0.02f) * 4f)
            "absent.noisefade" -> noiseFade(src, f(fx, "PROGRESS", t, f(fx, "progress", t, 0.5f)), time)
            "absent.spillcleanup" -> saturationVibrance(src, -0.15f, -0.2f)

            // --- Drawing / Stylize ---
            "absent.findedges", "absent.edgeline", "absent.edgeglow", "absent.contour", "absent.contourgrad" ->
                edgeStylize(src, fx, t, glow = id == "absent.edgeglow" || id == "absent.contourgrad")
            "absent.brushsketch" -> edgeStylize(src, fx, t, glow = false, smoothRadius = (f(fx, "RADIUSS", t, 2f) * 0.2f).roundToInt().coerceIn(0, 4), mixAlpha = f(fx, "alpha", t, 1f).coerceIn(0f, 1f))
            "absent.halftonedotscmyk" -> {
                val amt = f(fx, "amount", t, 100f).coerceIn(10f, 300f)
                val cell = (800f / amt).coerceIn(4f, 20f)
                halftoneCmyk(src, cell)
            }
            "absent.bbmaker" -> posterizeTint(src, 0xFFFFFFFF.toInt(), 6)
            "absent.pixelsorter" -> pixelSort(src, fx, t)

            // --- Distort family ---
            "absent.swirl4" -> swirl(src, fx, t)
            "absent.curl" -> pageCurl(src, fx, t)
            "absent.pinchbulgeinside" -> pinchInside(src, fx, t)
            "absent.polar" -> polarCoord(src)
            "absent.puddle", "absent.waterwave", "absent.rainyfalls", "absent.meltings" -> waveRipple(src, fx, t, time)
            "absent.watereflection" -> waterReflection(src, f(fx, "g_Amount", t, 0.8f) * 0.65f, time)
            "absent.warpdist", "absent.fractalwarp4", "absent.displacemap3", "absent.displacemaprad" ->
                warpNoise(src, fx, t, time)
            "absent.tilerotate2" -> tileTransform(src, fx, t, rotate = true)
            "absent.tileshift2" -> tileTransform(src, fx, t, rotate = false)
            "absent.hexshift" -> mosaic(src, f(fx, "size", t, 10f))
            "absent.crossglitch", "absent.glitchlines", "absent.glitchpixel",
            "absent.glitchrand", "absent.glitchvhs", "absent.newoffsetglitch", "absent.rgbglitch" ->
                glitchShift(src, fx, t, time, rgbSplit = id == "absent.rgbglitch" || id == "absent.glitchvhs" || id == "absent.glitchpixel")
            "absent.vrcombined", "absent.vrcombinednew", "absent.vrplayer" -> opticComp(src, 0.25f * f(fx, "dist", t, 1f))

            // --- Transform & Repeat ---
            "absent.transform" -> rasterTransform(src, fx, t)
            "absent.cornerpin3", "absent.cornerpin4" -> cornerPinWarp(src, fx, t, isPin4 = id == "absent.cornerpin4")
            "absent.grid" -> repeatGrid(src, i(fx, "count", t, 5).coerceIn(2, 6))
            "absent.line" -> repeatLine(src, i(fx, "count", t, 5).coerceIn(2, 8), f(fx, "angle", t, 0f))
            "absent.path", "absent.scatter" -> repeatScatter(src, i(fx, "count", t, 8).coerceIn(2, 10))
            "absent.radial" -> repeatRadial(src, i(fx, "count", t, 8).coerceIn(2, 12), f(fx, "sweep", t, 360f))

            else -> TryaProceduralEffects.apply(id, src, fx, t, time)
        }
    }

    private fun maskBlur(src: Bitmap, radius: Int): Bitmap {
        val b = SoftwareEffects.boxBlurPublic(src, radius, 2)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(b, 0f, 0f, null)
        c.drawBitmap(src, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
        if (b !== src) b.recycle()
        return out
    }

    private fun frostedGlass(src: Bitmap, amount: Float, time: Float): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val amp = amount.coerceIn(1f, 24f).roundToInt()
        for (y in 0 until h) for (x in 0 until w) {
            val n1 = sin(x * 12.9898f + y * 78.233f + time) * 43758.5453f
            val n2 = sin(x * 39.346f + y * 11.135f - time) * 24634.6345f
            val dx = (((n1 - floor(n1)) - 0.5f) * amp).roundToInt()
            val dy = (((n2 - floor(n2)) - 0.5f) * amp).roundToInt()
            out[y * w + x] = pix[(y + dy).coerceIn(0, h - 1) * w + (x + dx).coerceIn(0, w - 1)]
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun zoomBlur(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val s = f(fx, "strength", t, 0.15f).coerceIn(0f, 1.5f)
        if (s < 0.01f) return src
        val (ox, oy) = v2(fx, "centerPoint", t, 0f, 0f)
        val cx = src.width * 0.5f + ox * 0.35f
        val cy = src.height * 0.5f - oy * 0.35f
        val w = src.width
        val h = src.height
        val pix = SoftwareEffects.premulPixels(src)
        val out = IntArray(w * h)
        val samples = 9
        val invSc = FloatArray(samples) { k -> 1f / (1f + (k.toFloat() / (samples - 1)) * s * 0.45f) }
        val inv = 1f / samples
        val smp = FloatArray(4)
        for (y in 0 until h) {
            val ry = y - cy
            for (x in 0 until w) {
                val rx = x - cx
                var r = 0f; var g = 0f; var b = 0f; var a = 0f
                for (k in 0 until samples) {
                    val isc = invSc[k]
                    SoftwareEffects.samplePremulBilinear(pix, w, h, cx + rx * isc, cy + ry * isc, smp)
                    r += smp[0]; g += smp[1]; b += smp[2]; a += smp[3]
                }
                out[y * w + x] = SoftwareEffects.packPremul(r, g, b, a, inv)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun directionalMix(src: Bitmap, strength: Float, angleDeg: Float, rgb: Boolean): Bitmap {
        if (!rgb) return SoftwareEffects.directionalBlurExact(src, strength.coerceIn(1f, 36f), angleDeg, samples = 9)
        val w = src.width
        val h = src.height
        val pix = SoftwareEffects.premulPixels(src)
        val out = IntArray(w * h)
        val rad = Math.toRadians(angleDeg.toDouble())
        val dx = cos(rad).toFloat() * strength.coerceIn(1f, 36f)
        val dy = sin(rad).toFloat() * strength.coerceIn(1f, 36f)
        val samples = 5
        val inv = 1f / samples
        val s = FloatArray(4)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var rSum = 0f; var gSum = 0f; var bSum = 0f
                var arSum = 0f; var agSum = 0f; var abSum = 0f
                for (i in 0 until samples) {
                    val spread = (i.toFloat() / (samples - 1)) - 0.5f
                    val ox = dx * spread
                    val oy = dy * spread
                    // R shifted back, G centered, B shifted forward — balanced RGB average with zero magenta blowout.
                    SoftwareEffects.samplePremulBilinear(pix, w, h, x + ox - dx * 0.25f, y + oy - dy * 0.25f, s)
                    rSum += s[0]; arSum += s[3]
                    SoftwareEffects.samplePremulBilinear(pix, w, h, x + ox, y + oy, s)
                    gSum += s[1]; agSum += s[3]
                    SoftwareEffects.samplePremulBilinear(pix, w, h, x + ox + dx * 0.25f, y + oy + dy * 0.25f, s)
                    bSum += s[2]; abSum += s[3]
                }
                val a = (maxOf(arSum, maxOf(agSum, abSum)) * inv).roundToInt().coerceIn(0, 255)
                if (a == 0) {
                    out[y * w + x] = 0
                } else {
                    val r = if (arSum > 0.001f) (rSum * 255f / arSum).roundToInt().coerceIn(0, 255) else 0
                    val g = if (agSum > 0.001f) (gSum * 255f / agSum).roundToInt().coerceIn(0, 255) else 0
                    val b = if (abSum > 0.001f) (bSum * 255f / abSum).roundToInt().coerceIn(0, 255) else 0
                    out[y * w + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun vortexBlur(src: Bitmap, fx: XmlNode, t: Float, chromatic: Boolean): Bitmap {
        val rawStr = f(fx, "BLUR", t, f(fx, "strength", t, 0.15f))
        val angle = rawStr * 35f
        if (!chromatic) return SoftwareEffects.applySpinBlurPx(src, src.width * 0.5f, src.height * 0.5f, angle.coerceAtLeast(1f))
        val w = src.width
        val h = src.height
        val pix = SoftwareEffects.premulPixels(src)
        val out = IntArray(w * h)
        val cx = w * 0.5f
        val cy = h * 0.5f
        val samples = 5
        val shiftDeg = (angle * 0.28f).coerceAtLeast(1.5f)
        val inv = 1f / samples
        val cosR = FloatArray(samples)
        val sinR = FloatArray(samples)
        val cosG = FloatArray(samples)
        val sinG = FloatArray(samples)
        val cosB = FloatArray(samples)
        val sinB = FloatArray(samples)
        for (i in 0 until samples) {
            val spread = ((i.toFloat() / (samples - 1)) - 0.5f) * angle * 0.6f
            val rRad = Math.toRadians((spread - shiftDeg).toDouble())
            val gRad = Math.toRadians(spread.toDouble())
            val bRad = Math.toRadians((spread + shiftDeg).toDouble())
            cosR[i] = cos(rRad).toFloat(); sinR[i] = sin(rRad).toFloat()
            cosG[i] = cos(gRad).toFloat(); sinG[i] = sin(gRad).toFloat()
            cosB[i] = cos(bRad).toFloat(); sinB[i] = sin(bRad).toFloat()
        }
        val s = FloatArray(4)
        for (y in 0 until h) {
            val ry = y - cy
            for (x in 0 until w) {
                val rx = x - cx
                var rSum = 0f; var gSum = 0f; var bSum = 0f
                var arSum = 0f; var agSum = 0f; var abSum = 0f
                for (i in 0 until samples) {
                    SoftwareEffects.samplePremulBilinear(pix, w, h, cx + rx * cosR[i] - ry * sinR[i], cy + rx * sinR[i] + ry * cosR[i], s)
                    rSum += s[0]; arSum += s[3]
                    SoftwareEffects.samplePremulBilinear(pix, w, h, cx + rx * cosG[i] - ry * sinG[i], cy + rx * sinG[i] + ry * cosG[i], s)
                    gSum += s[1]; agSum += s[3]
                    SoftwareEffects.samplePremulBilinear(pix, w, h, cx + rx * cosB[i] - ry * sinB[i], cy + rx * sinB[i] + ry * cosB[i], s)
                    bSum += s[2]; abSum += s[3]
                }
                val a = (maxOf(arSum, maxOf(agSum, abSum)) * inv).roundToInt().coerceIn(0, 255)
                if (a == 0) {
                    out[y * w + x] = 0
                } else {
                    val r = if (arSum > 0.001f) (rSum * 255f / arSum).roundToInt().coerceIn(0, 255) else 0
                    val g = if (agSum > 0.001f) (gSum * 255f / agSum).roundToInt().coerceIn(0, 255) else 0
                    val b = if (abSum > 0.001f) (bSum * 255f / abSum).roundToInt().coerceIn(0, 255) else 0
                    out[y * w + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun mosaic(src: Bitmap, block: Float): Bitmap {
        val step = block.roundToInt().coerceIn(2, 48)
        val sw = (src.width / step).coerceAtLeast(1)
        val sh = (src.height / step).coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(src, sw, sh, false)
        val out = Bitmap.createScaledBitmap(small, src.width, src.height, false)
        small.recycle()
        return out
    }

    private fun sharpen(src: Bitmap, amount: Float): Bitmap {
        val k = amount.coerceIn(0f, 2f)
        val blur = SoftwareEffects.boxBlurPublic(src, 1, 1)
        val w = src.width; val h = src.height
        val sPix = IntArray(w * h); val bPix = IntArray(w * h)
        src.getPixels(sPix, 0, w, 0, 0, w, h)
        blur.getPixels(bPix, 0, w, 0, 0, w, h)
        if (blur !== src) blur.recycle()
        for (idx in sPix.indices) {
            val sp = sPix[idx]; val bp = bPix[idx]
            val a = sp and 0xFF000000.toInt()
            val r = (((sp ushr 16) and 0xFF) + (((sp ushr 16) and 0xFF) - ((bp ushr 16) and 0xFF)) * k).roundToInt().coerceIn(0, 255)
            val g = (((sp ushr 8) and 0xFF) + (((sp ushr 8) and 0xFF) - ((bp ushr 8) and 0xFF)) * k).roundToInt().coerceIn(0, 255)
            val b = ((sp and 0xFF) + ((sp and 0xFF) - (bp and 0xFF)) * k).roundToInt().coerceIn(0, 255)
            sPix[idx] = a or (r shl 16) or (g shl 8) or b
        }
        return Bitmap.createBitmap(sPix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun opticComp(src: Bitmap, fov: Float): Bitmap {
        val k = fov.coerceIn(-1f, 1.5f) * 0.45f
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val cx = w * 0.5f; val cy = h * 0.5f
        val norm = max(cx, cy).coerceAtLeast(1f)
        for (y in 0 until h) for (x in 0 until w) {
            val dx = (x - cx) / norm; val dy = (y - cy) / norm
            val r2 = dx * dx + dy * dy
            val scale = 1f + k * r2
            val sx = (cx + dx * scale * norm).roundToInt().coerceIn(0, w - 1)
            val sy = (cy + dy * scale * norm).roundToInt().coerceIn(0, h - 1)
            out[y * w + x] = pix[sy * w + sx]
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun channelMapRgb(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val rm = i(fx, "red", t, 0); val gm = i(fx, "green", t, 1)
        val bm = i(fx, "blue", t, 2); val am = i(fx, "alpha", t, 3)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        fun pick(p: Int, ch: Int): Int = when (ch) {
            0 -> (p ushr 16) and 0xFF
            1 -> (p ushr 8) and 0xFF
            2 -> p and 0xFF
            3 -> (p ushr 24) and 0xFF
            4 -> 255
            else -> 0
        }
        for (idx in pix.indices) {
            val p = pix[idx]
            pix[idx] = (pick(p, am) shl 24) or (pick(p, rm) shl 16) or (pick(p, gm) shl 8) or pick(p, bm)
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun channelMapHsv(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val hm = i(fx, "hue", t, 0); val sm = i(fx, "sat", t, 1); val vm = i(fx, "val", t, 2)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val hsv = FloatArray(3)
        fun pick(c: Int, ch: Int): Float = when (ch) { 0 -> hsv[0] / 360f; 1 -> hsv[1]; 2 -> hsv[2]; 3 -> Color.alpha(c) / 255f; else -> 1f }
        for (idx in pix.indices) {
            val p = pix[idx]
            Color.colorToHSV(p, hsv)
            val nh = (pick(p, hm) * 360f).coerceIn(0f, 360f)
            val ns = pick(p, sm).coerceIn(0f, 1f)
            val nv = pick(p, vm).coerceIn(0f, 1f)
            pix[idx] = Color.HSVToColor(Color.alpha(p), floatArrayOf(nh, ns, nv))
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun rgbSeparate(src: Bitmap, amount: Float, angleDeg: Float): Bitmap {
        val rad = Math.toRadians(angleDeg.toDouble())
        val rawOx = cos(rad) * amount.coerceIn(-40f, 40f)
        val rawOy = sin(rad) * amount.coerceIn(-40f, 40f)
        val ox = if (abs(amount) > 0.05f && abs(rawOx) < 1f && abs(rawOy) < 1f) (if (rawOx >= 0) 2 else -2) else rawOx.roundToInt()
        val oy = rawOy.roundToInt()
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val rp = pix[(y - oy).coerceIn(0, h - 1) * w + (x - ox).coerceIn(0, w - 1)]
            val gp = pix[y * w + x]
            val bp = pix[(y + oy).coerceIn(0, h - 1) * w + (x + ox).coerceIn(0, w - 1)]
            out[y * w + x] = (gp and 0xFF000000.toInt()) or (rp and 0x00FF0000) or (gp and 0x0000FF00) or (bp and 0x000000FF)
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun saturationVibrance(src: Bitmap, sat: Float, vib: Float): Bitmap {
        val cm = ColorMatrix().apply { setSaturation((1f + sat + vib * 0.5f).coerceIn(0f, 3f)) }
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(cm) })
        return out
    }

    private fun brightnessContrast(src: Bitmap, bright: Float, contrast: Float): Bitmap {
        val c = (1f + contrast).coerceIn(0.1f, 3f)
        val off = 128f * (1f - c) + bright * 255f
        val cm = ColorMatrix(floatArrayOf(c,0f,0f,0f,off, 0f,c,0f,0f,off, 0f,0f,c,0f,off, 0f,0f,0f,1f,0f))
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(cm) })
        return out
    }

    private fun threeTones(src: Bitmap, c1: Int, c2: Int, c3: Int, alpha: Float): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val k = alpha.coerceIn(0f, 1f)
        fun mix(a: Int, b: Int, t: Float): Int {
            val r = (Color.red(a) + (Color.red(b) - Color.red(a)) * t).roundToInt().coerceIn(0, 255)
            val g = (Color.green(a) + (Color.green(b) - Color.green(a)) * t).roundToInt().coerceIn(0, 255)
            val bl = (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).roundToInt().coerceIn(0, 255)
            return Color.rgb(r, g, bl)
        }
        for (idx in pix.indices) {
            val p = pix[idx]
            val lum = (((p ushr 16) and 0xFF) * 0.2126f + ((p ushr 8) and 0xFF) * 0.7152f + (p and 0xFF) * 0.0722f) / 255f
            val mapped = if (lum < 0.5f) mix(c1, c2, lum * 2f) else mix(c2, c3, (lum - 0.5f) * 2f)
            val fin = mix(p, mapped, k)
            pix[idx] = (p and 0xFF000000.toInt()) or (fin and 0x00FFFFFF)
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun fourColorGrad(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val c1 = col(fx, "color1", t, 0xFFFF3366.toInt()); val c2 = col(fx, "color2", t, 0xFF33FF99.toInt())
        val c3 = col(fx, "color3", t, 0xFF3366FF.toInt()); val c4 = col(fx, "color4", t, 0xFFFFCC33.toInt())
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        val p1 = Paint().apply {
            shader = LinearGradient(0f, 0f, src.width.toFloat(), src.height.toFloat(), c1, c3, Shader.TileMode.CLAMP)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            alpha = 180
        }
        val p2 = Paint().apply {
            shader = LinearGradient(src.width.toFloat(), 0f, 0f, src.height.toFloat(), c2, c4, Shader.TileMode.CLAMP)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            alpha = 120
        }
        c.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), p1)
        c.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), p2)
        // Re-apply source alpha mask so SCREEN never fills transparent padding around shapes/text.
        c.drawBitmap(src, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
        return out
    }

    private fun gradientOverlay(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val c1 = col(fx, "color1", t, 0xFFEE5533.toInt()); val c2 = col(fx, "color2", t, 0xFFFFEE88.toInt())
        val rad = Math.toRadians(f(fx, "angle", t, 0f).toDouble())
        val alpha = (f(fx, "alpha", t, 0.75f).coerceIn(0f, 1f) * 255f).roundToInt()
        val cx = src.width * 0.5f; val cy = src.height * 0.5f
        val len = hypot(cx, cy)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out); c.drawBitmap(src, 0f, 0f, null)
        val p = Paint().apply {
            shader = LinearGradient(
                cx - cos(rad).toFloat() * len, cy - sin(rad).toFloat() * len,
                cx + cos(rad).toFloat() * len, cy + sin(rad).toFloat() * len,
                c1, c2, Shader.TileMode.CLAMP,
            )
            this.alpha = alpha
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
        c.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), p)
        return out
    }

    private fun spectralMap(src: Bitmap, phase: Float): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        for (idx in pix.indices) {
            val p = pix[idx]
            val lum = (((p ushr 16) and 0xFF) * 0.2126f + ((p ushr 8) and 0xFF) * 0.7152f + (p and 0xFF) * 0.0722f) / 255f
            val hue = ((lum + phase) * 360f) % 360f
            pix[idx] = Color.HSVToColor(Color.alpha(p), floatArrayOf(if (hue < 0f) hue + 360f else hue, 0.9f, 0.95f))
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun replaceColor(src: Bitmap, from: Int, to: Int, tol: Float): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val fr = Color.red(from); val fg = Color.green(from); val fb = Color.blue(from)
        val maxD = tol.coerceIn(0.05f, 1f) * 441f
        for (idx in pix.indices) {
            val p = pix[idx]
            val dr = Color.red(p) - fr; val dg = Color.green(p) - fg; val db = Color.blue(p) - fb
            if (sqrt((dr * dr + dg * dg + db * db).toFloat()) < maxD) {
                pix[idx] = (p and 0xFF000000.toInt()) or (to and 0x00FFFFFF)
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun tintOverlay(src: Bitmap, color: Int, amount: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out); c.drawBitmap(src, 0f, 0f, null)
        val p = Paint().apply {
            this.color = Color.argb((amount.coerceIn(0f, 1f) * 255f).roundToInt(), Color.red(color), Color.green(color), Color.blue(color))
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
        c.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), p)
        return out
    }

    private fun highlightShadow(src: Bitmap, highlights: Float, shadows: Float): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val sLift = (shadows - 0.5f) * 0.25f
        val hLift = (highlights - 0.5f) * 0.25f
        for (idx in pix.indices) {
            val p = pix[idx]
            val a = p and 0xFF000000.toInt()
            val r = (p ushr 16) and 0xFF; val g = (p ushr 8) and 0xFF; val b = p and 0xFF
            val lum = (r * 0.2126f + g * 0.7152f + b * 0.0722f) / 255f
            val delta = (sLift * (1f - lum) * (1f - lum) + hLift * lum * lum) * 255f
            pix[idx] = a or ((r + delta).roundToInt().coerceIn(0, 255) shl 16) or
                ((g + delta).roundToInt().coerceIn(0, 255) shl 8) or
                (b + delta).roundToInt().coerceIn(0, 255)
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun colorHot(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val hue = f(fx, "tint", t, 60f)
        val tintCol = Color.HSVToColor(floatArrayOf(((hue % 360f) + 360f) % 360f, 0.85f, 1f))
        return tintOverlay(src, tintCol, 0.42f)
    }

    private fun mTint(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val progA = f(fx, "progressa", t, 1.4f)
        val alpha = f(fx, "alpha", t, 0.5f).coerceIn(0f, 1f)
        val tintCol = Color.HSVToColor(floatArrayOf((progA * 110f) % 360f, 0.75f, 0.95f))
        return tintOverlay(src, tintCol, alpha * 0.65f)
    }

    private fun colorTune2(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val (_, liftG) = v2(fx, "lift", t, 0f, 1f)
        val (_, gammaG) = v2(fx, "gamma", t, 0f, 1f)
        val (_, gainG) = v2(fx, "gain", t, 0f, 1f)
        val (_, offG) = v2(fx, "offset", t, 0f, 1f)
        val bright = (liftG - 1f) * 0.15f + (offG - 1f) * 0.15f + 0.04f
        val contrast = ((gainG - 1f) * 0.35f + (gammaG - 1f) * 0.25f + 0.12f).coerceIn(-0.6f, 1.2f)
        return brightnessContrast(src, bright, contrast)
    }

    private fun toneCurve(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val darks = f(fx, "darks", t, 0f)
        val shadows = f(fx, "shadows", t, 0f)
        val lights = f(fx, "lights", t, 0f)
        val highlights = f(fx, "highlights", t, 0f)
        val alpha = f(fx, "alpha", t, 1f).coerceIn(0f, 1f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val lut = IntArray(256) { v ->
            val x = v / 255f
            val baseS = (x - 0.5f) * 1.12f + 0.5f
            val delta = darks * (1f - x).pow(3) + shadows * (1f - x) * (1f - x) * x * 4f +
                lights * x * (1f - x) * 2f + highlights * x * x * x
            val y = x + ((baseS - x) * 0.45f + delta * 0.5f) * alpha
            (y * 255f).roundToInt().coerceIn(0, 255)
        }
        for (idx in pix.indices) {
            val p = pix[idx]
            pix[idx] = (p and 0xFF000000.toInt()) or (lut[(p ushr 16) and 0xFF] shl 16) or (lut[(p ushr 8) and 0xFF] shl 8) or lut[p and 0xFF]
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun lutGrade(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val level = f(fx, "lutLevel", t, 1f).coerceIn(0f, 1f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        for (idx in pix.indices) {
            val p = pix[idx]
            val a = p and 0xFF000000.toInt()
            val r = (p ushr 16) and 0xFF; val g = (p ushr 8) and 0xFF; val b = p and 0xFF
            val tr = (r * 1.06f + 6f).coerceIn(0f, 255f)
            val tg = (g * 1.01f).coerceIn(0f, 255f)
            val tb = (b * 0.92f + 8f).coerceIn(0f, 255f)
            val nr = (r + (tr - r) * level).roundToInt().coerceIn(0, 255)
            val ng = (g + (tg - g) * level).roundToInt().coerceIn(0, 255)
            val nb = (b + (tb - b) * level).roundToInt().coerceIn(0, 255)
            pix[idx] = a or (nr shl 16) or (ng shl 8) or nb
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun freePalette(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val pal = listOf(
            col(fx, "colora", t, 0xFF684C41.toInt()),
            col(fx, "colorb", t, 0xFF4FA3A5.toInt()),
            col(fx, "colorc", t, 0xFFFDAE38.toInt()),
            col(fx, "colord", t, 0xFFF75435.toInt()),
            col(fx, "color35", t, 0xFF1E2239.toInt()),
            col(fx, "color36", t, 0xFF00FFA8.toInt()),
        )
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        for (idx in pix.indices) {
            val p = pix[idx]
            val lum = (((p ushr 16) and 0xFF) * 0.2126f + ((p ushr 8) and 0xFF) * 0.7152f + (p and 0xFF) * 0.0722f) / 255f
            val c = pal[(lum * pal.size).toInt().coerceIn(0, pal.lastIndex)]
            pix[idx] = (p and 0xFF000000.toInt()) or (c and 0x00FFFFFF)
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun glowVariant(src: Bitmap, fx: XmlNode, t: Float, dark: Boolean): Bitmap {
        val s = f(fx, "strength", t, f(fx, "radius", t, 0.2f)).coerceIn(0.02f, 1.5f)
        val r = (s * 48f).roundToInt().coerceIn(2, 24)
        val blur = SoftwareEffects.boxBlurPublic(src, r, 2)
        val tint = col(fx, "color", t, col(fx, "colblend", t, 0xFFFF5566.toInt()))
        val alphaVal = f(fx, "alpha", t, f(fx, "oalpha", t, f(fx, "intensity", t, 0.75f))).coerceIn(0.05f, 1.5f)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            alpha = (alphaVal * 200f).roundToInt().coerceIn(40, 255)
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply {
                setScale(Color.red(tint) / 255f, Color.green(tint) / 255f, Color.blue(tint) / 255f, 1f)
            })
            xfermode = PorterDuffXfermode(if (dark) PorterDuff.Mode.MULTIPLY else PorterDuff.Mode.SCREEN)
        }
        c.drawBitmap(src, 0f, 0f, null)
        c.drawBitmap(blur, 0f, 0f, p)
        if (blur !== src) blur.recycle()
        return out
    }

    private fun longShadow(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val rad = Math.toRadians(f(fx, "angle", t, 45f).toDouble())
        val dist = f(fx, "length", t, f(fx, "size", t, 28f)).coerceIn(4f, 60f)
        val sc = col(fx, "color", t, 0xFF000000.toInt())
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(0f,0f,0f,0f,Color.red(sc).toFloat(), 0f,0f,0f,0f,Color.green(sc).toFloat(), 0f,0f,0f,0f,Color.blue(sc).toFloat(), 0f,0f,0f,0.6f,0f)))
        }
        val steps = 12
        for (k in steps downTo 1) {
            val fDist = (k.toFloat() / steps) * dist
            c.drawBitmap(src, cos(rad).toFloat() * fDist, sin(rad).toFloat() * fDist, p)
        }
        c.drawBitmap(src, 0f, 0f, null)
        return out
    }

    private fun lightRays(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val (ox, oy) = v2(fx, "centerPoint", t, 0f, 0f)
        val cx = src.width * 0.5f + ox * 0.35f; val cy = src.height * 0.5f - oy * 0.35f
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            alpha = 38
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        val m = Matrix()
        for (k in 1..6) {
            val sc = 1f + k * 0.08f
            m.setScale(sc, sc, cx, cy)
            c.drawBitmap(src, m, p)
        }
        return out
    }

    private fun dither(src: Bitmap, strength: Float): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val s = strength.coerceIn(0.1f, 1f) * 64f
        for (y in 0 until h) for (x in 0 until w) {
            val p = pix[y * w + x]
            val bias = if (((x + y) and 1) == 0) s else -s
            val r = (Color.red(p) + bias).roundToInt().coerceIn(0, 255) and 0xE0
            val g = (Color.green(p) + bias).roundToInt().coerceIn(0, 255) and 0xE0
            val bl = (Color.blue(p) + bias).roundToInt().coerceIn(0, 255) and 0xE0
            pix[y * w + x] = (p and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or bl
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun posterizeTint(src: Bitmap, tint: Int, levels: Int): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val step = 255f / (levels - 1).coerceAtLeast(1)
        val tr = Color.red(tint) / 255f; val tg = Color.green(tint) / 255f; val tb = Color.blue(tint) / 255f
        for (idx in pix.indices) {
            val p = pix[idx]
            val lum = (((p ushr 16) and 0xFF) * 0.2126f + ((p ushr 8) and 0xFF) * 0.7152f + (p and 0xFF) * 0.0722f)
            val q = ((lum / step).roundToInt() * step).coerceIn(0f, 255f)
            pix[idx] = (p and 0xFF000000.toInt()) or ((q * tr).roundToInt() shl 16) or ((q * tg).roundToInt() shl 8) or (q * tb).roundToInt()
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyFade(src: Bitmap, t: Float, inTime: Float, outTime: Float): Bitmap {
        val fadeIn = if (inTime > 0.001f) (t / inTime.coerceIn(0.01f, 1f)).coerceIn(0f, 1f) else 1f
        val fadeOut = if (outTime > 0.001f) ((1f - t) / outTime.coerceIn(0.01f, 1f)).coerceIn(0f, 1f) else 1f
        val a = min(fadeIn, fadeOut).coerceIn(0f, 1f)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        if (a <= 0.001f) return out
        Canvas(out).drawBitmap(src, 0f, 0f, Paint().apply { alpha = (a * 255f).roundToInt() })
        return out
    }

    private fun applyFeather(src: Bitmap, strength: Float): Bitmap {
        val r = (strength.coerceIn(0.01f, 0.8f) * min(src.width, src.height) * 0.25f).roundToInt().coerceIn(2, 24)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out); c.drawBitmap(src, 0f, 0f, null)
        val rad = max(src.width, src.height) * 0.5f
        val p = Paint().apply {
            shader = RadialGradient(src.width * 0.5f, src.height * 0.5f, rad, intArrayOf(Color.WHITE, Color.TRANSPARENT), floatArrayOf((1f - r / rad).coerceIn(0.2f, 0.9f), 1f), Shader.TileMode.CLAMP)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        c.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), p)
        return out
    }

    private fun linearWipe(src: Bitmap, fx: XmlNode, t: Float, burn: Boolean): Bitmap {
        val start = if (burn) 0f else f(fx, "start", t, 0f).coerceIn(0f, 1f)
        val end = if (burn) (1f - f(fx, "deltab", t, 0.5f).coerceIn(0.05f, 0.95f)) else f(fx, "end", t, 1f).coerceIn(0f, 1f)
        val rad = Math.toRadians(f(fx, "angle", t, 0f).toDouble())
        val cs = cos(rad).toFloat(); val sn = sin(rad).toFloat()
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val burnCol = col(fx, "color", t, 0xFFFF6600.toInt())
        for (y in 0 until h) {
            val ny = y.toFloat() / h - 0.5f
            for (x in 0 until w) {
                val nx = x.toFloat() / w - 0.5f
                val u = nx * cs + ny * sn + 0.5f
                if (u < start || u > end) {
                    pix[y * w + x] = 0
                } else if (burn && (end - u) < 0.04f && pix[y * w + x] != 0) {
                    pix[y * w + x] = (pix[y * w + x] and 0xFF000000.toInt()) or (burnCol and 0x00FFFFFF)
                }
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun radialWipe(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val prog = f(fx, "progress", t, 45f)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out); c.drawBitmap(src, 0f, 0f, null)
        val frac = (prog / 360f).coerceIn(0.01f, 0.99f)
        val p = Paint().apply {
            shader = SweepGradient(src.width * 0.5f, src.height * 0.5f, intArrayOf(Color.WHITE, Color.WHITE, Color.TRANSPARENT, Color.TRANSPARENT), floatArrayOf(0f, frac, frac + 0.01f, 1f))
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        }
        c.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), p)
        return out
    }

    private fun noiseFade(src: Bitmap, progress: Float, time: Float): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val cut = progress.coerceIn(0f, 1f)
        for (y in 0 until h) for (x in 0 until w) {
            val n = sin(x * 0.17f + y * 0.29f + time) * cos(x * 0.23f - y * 0.11f) * 0.5f + 0.5f
            if (n < cut) pix[y * w + x] = 0
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun matteChoke(src: Bitmap, choke: Float, invert: Boolean): Bitmap {
        val r = abs(choke).roundToInt().coerceIn(1, 14)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val shrink = choke >= 0f
        for (y in 0 until h) for (x in 0 until w) {
            var targetA = if (shrink) 255 else 0
            for (dy in -r..r step 2) for (dx in -r..r step 2) {
                val a = (pix[(y + dy).coerceIn(0, h - 1) * w + (x + dx).coerceIn(0, w - 1)] ushr 24) and 0xFF
                if (shrink) { if (a < targetA) targetA = a } else { if (a > targetA) targetA = a }
            }
            if (invert) targetA = 255 - targetA
            out[y * w + x] = (targetA shl 24) or (pix[y * w + x] and 0x00FFFFFF)
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun edgeStylize(
        src: Bitmap,
        fx: XmlNode,
        t: Float,
        glow: Boolean,
        smoothRadius: Int = 0,
        mixAlpha: Float = 1f,
    ): Bitmap {
        val work = if (smoothRadius > 0) SoftwareEffects.boxBlurPublic(src, smoothRadius, 1) else src
        val w = work.width; val h = work.height
        val pix = IntArray(w * h); work.getPixels(pix, 0, w, 0, 0, w, h)
        if (work !== src) work.recycle()
        val out = IntArray(w * h)
        val tint = col(fx, "fillColor", t, col(fx, "color1", t, col(fx, "color", t, 0xFF00EEFF.toInt())))
        val tr = Color.red(tint); val tg = Color.green(tint); val tb = Color.blue(tint)
        val inv = b(fx, "invert", t, false)
        fun lum(p: Int) = ((p ushr 16) and 0xFF) * 0.3f + ((p ushr 8) and 0xFF) * 0.59f + (p and 0xFF) * 0.11f
        for (y in 0 until h) {
            val yUp = (y - 1).coerceAtLeast(0) * w
            val yDn = (y + 1).coerceAtMost(h - 1) * w
            val row = y * w
            for (x in 0 until w) {
                val xL = (x - 1).coerceAtLeast(0)
                val xR = (x + 1).coerceAtMost(w - 1)
                val gx = abs(lum(pix[row + xR]) - lum(pix[row + xL]))
                val gy = abs(lum(pix[yDn + x]) - lum(pix[yUp + x]))
                var e = ((gx + gy) * 1.8f).coerceIn(0f, 255f) / 255f
                if (inv) e = 1f - e
                val a = (Color.alpha(pix[row + x]) * mixAlpha).roundToInt().coerceIn(0, 255)
                out[row + x] = if (glow) Color.argb(a, (e * tr).roundToInt(), (e * tg).roundToInt(), (e * tb).roundToInt())
                else Color.argb(a, (e * 255f).roundToInt(), (e * 255f).roundToInt(), (e * 255f).roundToInt())
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun halftoneCmyk(src: Bitmap, size: Float): Bitmap {
        val cell = size.coerceIn(4f, 24f)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.WHITE)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        var y = 0f
        while (y < src.height) {
            var x = 0f
            while (x < src.width) {
                val px = src.getPixel(x.toInt().coerceIn(0, src.width - 1), y.toInt().coerceIn(0, src.height - 1))
                val pa = Color.alpha(px)
                if (pa > 0) {
                    val r = Color.red(px) / 255f; val g = Color.green(px) / 255f; val bl = Color.blue(px) / 255f
                    p.color = Color.argb(180, 0, 200, 255); c.drawCircle(x, y, cell * 0.45f * (1f - r), p)
                    p.color = Color.argb(180, 255, 0, 180); c.drawCircle(x + 2f, y + 1f, cell * 0.45f * (1f - g), p)
                    p.color = Color.argb(180, 255, 220, 0); c.drawCircle(x + 1f, y + 2f, cell * 0.45f * (1f - bl), p)
                }
                x += cell
            }
            y += cell
        }
        // Preserve original alpha mask so transparent shapes keep transparent backgrounds.
        c.drawBitmap(src, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
        return out
    }

    private fun pixelSort(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val th = f(fx, "progressb", t, f(fx, "threshold", t, 0f)).let { if (it <= 0.02f) 0.25f else it }
        val cut = (th.coerceIn(0.05f, 0.95f) * 255f).toInt()
        fun lum(p: Int): Int = (((p ushr 16) and 0xFF) * 77 + ((p ushr 8) and 0xFF) * 150 + (p and 0xFF) * 29) ushr 8
        for (y in 0 until h) {
            val row = y * w
            var x = 0
            while (x < w) {
                val p = pix[row + x]
                if (((p ushr 24) and 0xFF) >= 16 && lum(p) > cut) {
                    val start = x
                    while (x < w && ((pix[row + x] ushr 24) and 0xFF) >= 16 && lum(pix[row + x]) > cut) x++
                    val len = x - start
                    if (len > 3) {
                        val span = Array(len) { pix[row + start + it] }
                        span.sortBy { lum(it) }
                        for (i in 0 until len) pix[row + start + i] = span[i]
                    }
                } else x++
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun pageCurl(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val offset = f(fx, "offset", t, 0.5f).coerceIn(0f, 1f)
        val radius = f(fx, "radius", t, 1f).coerceIn(0.1f, 3f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val foldX = w * (1f - offset * 0.45f)
        val band = max(8f, w * 0.14f * radius)
        for (y in 0 until h) for (x in 0 until w) {
            val d = x - foldX
            if (d > band) {
                out[y * w + x] = 0
            } else if (d > 0f) {
                val k = d / band
                val sx = (foldX - d).roundToInt().coerceIn(0, w - 1)
                val p = pix[y * w + sx]
                val shade = (0.75f + 0.25f * sin(k * PI.toFloat()))
                val a = p and 0xFF000000.toInt()
                val r = (((p ushr 16) and 0xFF) * shade).roundToInt().coerceIn(0, 255)
                val g = (((p ushr 8) and 0xFF) * shade).roundToInt().coerceIn(0, 255)
                val bl = ((p and 0xFF) * shade).roundToInt().coerceIn(0, 255)
                out[y * w + x] = a or (r shl 16) or (g shl 8) or bl
            } else {
                out[y * w + x] = pix[y * w + x]
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun swirl(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val strength = f(fx, "strength", t, 0.25f) * 6f
        val radius = f(fx, "radius", t, 0.45f).coerceAtLeast(0.05f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val cx = w * 0.5f; val cy = h * 0.5f; val rMax = radius * min(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val dx = x - cx; val dy = y - cy; val d = hypot(dx, dy)
            val ang = if (d < rMax) strength * (1f - d / rMax) else 0f
            val cs = cos(ang); val sn = sin(ang)
            val sx = (cx + dx * cs - dy * sn).roundToInt().coerceIn(0, w - 1)
            val sy = (cy + dx * sn + dy * cs).roundToInt().coerceIn(0, h - 1)
            out[y * w + x] = pix[sy * w + sx]
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun pinchInside(src: Bitmap, fx: XmlNode, t: Float): Bitmap = opticComp(src, -f(fx, "strength", t, 0.6f))

    private fun polarCoord(src: Bitmap): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val cx = w * 0.5f; val cy = h * 0.5f; val maxR = hypot(cx, cy).coerceAtLeast(1f)
        for (y in 0 until h) for (x in 0 until w) {
            val ang = (atan2(y - cy, x - cx) / (2f * PI.toFloat()) + 0.5f).coerceIn(0f, 0.999f)
            val rad = (hypot(x - cx, y - cy) / maxR).coerceIn(0f, 0.999f)
            out[y * w + x] = pix[(rad * h).toInt() * w + (ang * w).toInt()]
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun waveRipple(src: Bitmap, fx: XmlNode, t: Float, time: Float): Bitmap {
        val amp = f(fx, "STR", t, f(fx, "xdistort", t, 0f) * 200f).let {
            if (it > 0f) it * 4f else f(fx, "GRV", t, f(fx, "strength", t, f(fx, "magnitude", t, 8f))) * 3f
        }.coerceIn(4f, 42f)
        val freq = (200f / f(fx, "FREQ", t, f(fx, "spacing", t, 8f)).coerceAtLeast(2f)).coerceIn(6f, 48f)
        val prog = f(fx, "PROGRESS", t, f(fx, "EVO", t, 1f)) + time
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val sx = (x + sin(y / freq + prog * 3f) * amp).roundToInt().coerceIn(0, w - 1)
            val sy = (y + cos(x / freq + prog * 2.5f) * amp * 0.5f).roundToInt().coerceIn(0, h - 1)
            out[y * w + x] = pix[sy * w + sx]
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun waterReflection(src: Bitmap, pos: Float, time: Float): Bitmap {
        val w = src.width; val h = src.height
        val split = (pos.coerceIn(0.2f, 0.85f) * h).toInt()
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out); c.drawBitmap(src, 0f, 0f, null)
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val ref = IntArray(w * h)
        for (y in split until h) {
            val srcY = (split - (y - split)).coerceIn(0, h - 1)
            val shift = (sin((y - split) * 0.25f + time * 4f) * 5f).roundToInt()
            for (x in 0 until w) ref[y * w + x] = pix[srcY * w + (x + shift).coerceIn(0, w - 1)]
        }
        val refBmp = Bitmap.createBitmap(ref, w, h, Bitmap.Config.ARGB_8888)
        c.drawBitmap(refBmp, 0f, 0f, Paint().apply { alpha = 210 })
        refBmp.recycle()
        return out
    }

    private fun warpNoise(src: Bitmap, fx: XmlNode, t: Float, time: Float): Bitmap {
        val (ox, oy) = v2(fx, "offs", t, 0f, 0f)
        val radOff = f(fx, "offsRadius", t, 0f)
        val amp = (f(fx, "mag", t, f(fx, "amp", t, 0.1f)) * 45f + hypot(ox, oy) * 0.2f + abs(radOff) * 0.2f).coerceIn(4f, 48f)
        val freq = (24f / f(fx, "scale", t, f(fx, "scaleuv", t, 1f)).coerceAtLeast(0.2f)).coerceIn(6f, 60f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val dx = (sin(y / freq + time * 2f) + 0.5f * cos(y / (freq * 0.5f) - time)) * amp
            val dy = (cos(x / freq + time * 1.7f) + 0.5f * sin(x / (freq * 0.5f) + time)) * amp * 0.6f
            val sx = (x + dx).roundToInt().coerceIn(0, w - 1)
            val sy = (y + dy).roundToInt().coerceIn(0, h - 1)
            out[y * w + x] = pix[sy * w + sx]
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun tileTransform(src: Bitmap, fx: XmlNode, t: Float, rotate: Boolean): Bitmap {
        val amount = f(fx, "amount", t, 10f).coerceIn(2f, 16f)
        val shiftStr = f(fx, "strength", t, 0.1f).let { if (abs(it) < 0.01f) 0.25f else it }
        val w = src.width; val h = src.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val cw = w / amount; val ch = h / amount
        val m = Matrix()
        var row = 0
        while (row * ch < h) {
            var colIdx = 0
            while (colIdx * cw < w) {
                c.save()
                c.clipRect(colIdx * cw, row * ch, (colIdx + 1) * cw, (row + 1) * ch)
                if (rotate) {
                    m.setRotate(f(fx, "rotation", t, 45f) * ((row + colIdx) % 2 * 2 - 1), colIdx * cw + cw * 0.5f, row * ch + ch * 0.5f)
                    c.drawBitmap(src, m, null)
                } else {
                    val shift = cw * shiftStr * if (row % 2 == 0) 2.5f else -2.5f
                    c.drawBitmap(src, shift, 0f, null)
                }
                c.restore()
                colIdx++
            }
            row++
        }
        return out
    }

    private fun glitchShift(src: Bitmap, fx: XmlNode, t: Float, time: Float, rgbSplit: Boolean): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val strength = (
            f(fx, "glitchAmplitude", t,
                f(fx, "progressd", t,
                    f(fx, "progressr", t, f(fx, "AMOUNT", t, 10f) * 0.04f)))
            ).coerceIn(0.08f, 1.2f)
        val bandH = max(4, h / 18)
        for (y in 0 until h) {
            val band = y / bandH
            val n = sin(band * 17.3f + floor(time * 8f) * 3.1f)
            val shift = if (abs(n) > 0.35f) (n * strength * w * 0.14f).roundToInt() else 0
            val split = if (rgbSplit || shift != 0) max(3, (strength * 10f).roundToInt()) else 0
            for (x in 0 until w) {
                val rp = pix[y * w + (x + shift - split).coerceIn(0, w - 1)]
                val gp = pix[y * w + (x + shift).coerceIn(0, w - 1)]
                val bp = pix[y * w + (x + shift + split).coerceIn(0, w - 1)]
                out[y * w + x] = (gp and 0xFF000000.toInt()) or (rp and 0x00FF0000) or (gp and 0x0000FF00) or (bp and 0x000000FF)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun rasterTransform(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val scale = f(fx, "scale", t, 1f).coerceIn(0.1f, 5f)
        val angle = f(fx, "angle", t, 0f)
        val (ox, oy) = v2(fx, "offset", t, 0f, 0f)
        val alpha = (f(fx, "alpha", t, 1f).coerceIn(0f, 1f) * 255f).roundToInt()
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val m = Matrix().apply {
            postScale(scale, scale, src.width * 0.5f, src.height * 0.5f)
            postRotate(angle, src.width * 0.5f, src.height * 0.5f)
            postTranslate(ox * 0.35f, -oy * 0.35f)
        }
        Canvas(out).drawBitmap(src, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.alpha = alpha })
        return out
    }

    private fun cornerPinWarp(src: Bitmap, fx: XmlNode, t: Float, isPin4: Boolean): Bitmap {
        val w = src.width.toFloat(); val h = src.height.toFloat()
        val srcPts = floatArrayOf(0f, 0f, w, 0f, 0f, h, w, h)
        val dstPts = if (isPin4) {
            val (tlx, tly) = v2(fx, "tl", t, 0f, 1f)
            val (trx, try_) = v2(fx, "tr", t, 1f, 1f)
            val (blx, bly) = v2(fx, "bl", t, 0f, 0f)
            val (brx, bry) = v2(fx, "br", t, 1f, 0f)
            floatArrayOf(
                tlx * w, (1f - tly) * h,
                trx * w, (1f - try_) * h,
                blx * w, (1f - bly) * h,
                brx * w, (1f - bry) * h,
            )
        } else {
            val sc = f(fx, "scale", t, 0.75f).coerceIn(0.2f, 2f)
            val (sx, sy) = v2(fx, "stretch", t, 1f, 1f)
            val (tlx, tly) = v2(fx, "TL", t, 0f, 0f)
            val (trx, try_) = v2(fx, "TR", t, 0f, 0f)
            val (blx, bly) = v2(fx, "BL", t, 0f, 0f)
            val (brx, bry) = v2(fx, "BR", t, 0f, 0f)
            val mx = w * (1f - sc * sx) * 0.5f
            val my = h * (1f - sc * sy) * 0.5f
            floatArrayOf(
                mx + tlx * 0.2f, my - tly * 0.2f,
                w - mx + trx * 0.2f, my - try_ * 0.2f,
                mx + blx * 0.2f, h - my - bly * 0.2f,
                w - mx + brx * 0.2f, h - my - bry * 0.2f,
            )
        }
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val m = Matrix()
        m.setPolyToPoly(srcPts, 0, dstPts, 0, 4)
        Canvas(out).drawBitmap(src, m, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        return out
    }

    private fun repeatGrid(src: Bitmap, count: Int): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val cw = src.width.toFloat() / count; val ch = src.height.toFloat() / count
        val small = Bitmap.createScaledBitmap(src, cw.toInt().coerceAtLeast(1), ch.toInt().coerceAtLeast(1), true)
        for (y in 0 until count) for (x in 0 until count) c.drawBitmap(small, x * cw, y * ch, null)
        small.recycle()
        return out
    }

    private fun repeatLine(src: Bitmap, count: Int, angleDeg: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val rad = Math.toRadians(angleDeg.toDouble())
        val step = min(src.width, src.height) * 0.12f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = (255 / count).coerceAtLeast(60) }
        for (k in 0 until count) {
            val d = (k - count * 0.5f) * step
            c.drawBitmap(src, cos(rad).toFloat() * d, sin(rad).toFloat() * d, p)
        }
        return out
    }

    private fun repeatScatter(src: Bitmap, count: Int): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val m = Matrix()
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 190 }
        for (k in 0 until count) {
            val rx = sin(k * 12.9f) * src.width * 0.25f
            val ry = cos(k * 27.4f) * src.height * 0.25f
            m.reset(); m.postScale(0.55f, 0.55f, src.width * 0.5f, src.height * 0.5f); m.postTranslate(rx, ry)
            c.drawBitmap(src, m, p)
        }
        return out
    }

    private fun repeatRadial(src: Bitmap, count: Int, sweepDeg: Float = 360f): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val m = Matrix()
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 180 }
        val cx = src.width * 0.5f; val cy = src.height * 0.5f
        for (k in 0 until count) {
            m.setRotate(k * (sweepDeg / count.coerceAtLeast(1)), cx, cy)
            c.drawBitmap(src, m, p)
        }
        return out
    }
}
