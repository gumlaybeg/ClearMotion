package app.absentmotion.engine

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
import app.absentmotion.model.XmlNode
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
                val s = f(fx, "strength", t, f(fx, "radius", t, 0.15f))
                val r = (s * min(src.width, src.height) * 0.08f).roundToInt().coerceIn(0, 28)
                val passes = if (id == "absent.gaussianblurplus" || id == "absent.lensblurobs") 3 else 2
                if (id == "absent.maskblur") maskBlur(src, r) else SoftwareEffects.boxBlurPublic(src, r, passes)
            }
            "absent.frostednew" -> frostedGlass(src, f(fx, "strength", t, f(fx, "amount", t, 12f)), time)
            "absent.zoomblur3" -> zoomBlur(src, fx, t)
            "absent.moblurplus" -> directionalMix(src, f(fx, "strength", t, 12f), f(fx, "angle", t, 0f), false)
            "absent.rgbmoblur" -> directionalMix(src, f(fx, "strength", t, 10f), f(fx, "angle", t, 0f), true)
            "absent.vortexblur" -> vortexBlur(src, fx, t, false)
            "absent.smoothchromatic" -> vortexBlur(src, fx, t, true)
            "absent.mosaic" -> mosaic(src, f(fx, "size", t, f(fx, "blockSize", t, 16f)))
            "absent.newsharpen", "absent.sharpenv3", "absent.qualityfixer", "absent.hdr" ->
                sharpen(src, f(fx, "strength", t, f(fx, "amount", t, 0.5f)))
            "absent.opticcompesation" -> opticComp(src, f(fx, "fov", t, f(fx, "strength", t, 0.35f)))

            // --- Color family ---
            "absent.channelmap" -> channelMapRgb(src, fx, t)
            "absent.channelmaphsv" -> channelMapHsv(src, fx, t)
            "absent.chromabbr", "absent.rgbsep", "absent.rgbsepnew", "absent.lensd" ->
                rgbSeparate(src, f(fx, "strength", t, f(fx, "offset", t, f(fx, "amount", t, 6f))), f(fx, "angle", t, 0f))
            "absent.satvib" -> saturationVibrance(src, f(fx, "saturation", t, 0f), f(fx, "vib", t, 0f))
            "absent.highlightshadow" -> brightnessContrast(src, f(fx, "highlights", t, 0.1f) * 0.4f, f(fx, "shadows", t, 0.1f) * 0.4f)
            "absent.threetones" -> threeTones(src, col(fx, "color1", t, 0xFF0000FF.toInt()), col(fx, "color2", t, 0xFFFF0000.toInt()), col(fx, "color3", t, 0xFF00FF00.toInt()), f(fx, "alphab", t, 1f))
            "absent.fourcolorgradient" -> fourColorGrad(src, fx, t)
            "absent.gradientoverlay2" -> gradientOverlay(src, fx, t)
            "absent.spectralmap" -> spectralMap(src, f(fx, "phase", t, 0f))
            "absent.replacecolor" -> replaceColor(src, col(fx, "fromColor", t, col(fx, "color1", t, 0xFF00FF00.toInt())), col(fx, "toColor", t, col(fx, "color2", t, 0xFF0088FF.toInt())), f(fx, "threshold", t, 0.25f))
            "absent.colorhot", "absent.mtint" -> tintOverlay(src, col(fx, "color", t, 0xFFFF5500.toInt()), f(fx, "strength", t, f(fx, "amount", t, 0.45f)))
            "absent.colortune2", "absent.tonecurve", "absent.lutreader" ->
                brightnessContrast(src, f(fx, "brightness", t, f(fx, "exposure", t, 0.04f)), f(fx, "contrast", t, 0.12f))
            "absent.softglow", "absent.deepglow2", "absent.darkglow" ->
                glowVariant(src, fx, t, dark = id == "absent.darkglow")
            "absent.longshadow2", "absent.radialshadow2" -> longShadow(src, fx, t)
            "absent.rays", "absent.starstreak" -> lightRays(src, fx, t)
            "absent.newdithering" -> dither(src, f(fx, "strength", t, 0.5f))
            "absent.money" -> posterizeTint(src, 0xFF22AA55.toInt(), 4)
            "absent.freepalette" -> posterizeTint(src, col(fx, "color", t, 0xFFFFAA44.toInt()), 5)

            // --- Opacity & Matte ---
            "absent.fade" -> applyFade(src, t, f(fx, "inTime", t, 0.25f), f(fx, "outTime", t, 0.25f))
            "absent.feather" -> applyFeather(src, f(fx, "strength", t, 0.15f))
            "absent.wipe2new", "absent.burningwipe" -> linearWipe(src, fx, t, burn = id == "absent.burningwipe")
            "absent.radialwipe" -> radialWipe(src, fx, t)
            "absent.mattechoke", "absent.smoothedges" -> applyFeather(src, f(fx, "strength", t, 0.08f))
            "absent.noisefade" -> noiseFade(src, f(fx, "progress", t, f(fx, "strength", t, 0.35f)), time)
            "absent.spillcleanup" -> saturationVibrance(src, -0.15f, -0.2f)

            // --- Drawing / Stylize ---
            "absent.findedges", "absent.edgeline", "absent.edgeglow", "absent.contour", "absent.contourgrad" ->
                edgeStylize(src, fx, t, glow = id == "absent.edgeglow" || id == "absent.contourgrad")
            "absent.brushsketch" -> edgeStylize(src, fx, t, glow = false)
            "absent.halftonedotscmyk" -> halftoneCmyk(src, f(fx, "size", t, 8f))
            "absent.bbmaker" -> posterizeTint(src, 0xFFFFFFFF.toInt(), 6)
            "absent.pixelsorter" -> pixelSort(src, f(fx, "threshold", t, 0.45f))

            // --- Distort family ---
            "absent.swirl4", "absent.curl" -> swirl(src, fx, t)
            "absent.pinchbulgeinside" -> pinchInside(src, fx, t)
            "absent.polar" -> polarCoord(src)
            "absent.puddle", "absent.waterwave", "absent.rainyfalls", "absent.meltings" -> waveRipple(src, fx, t, time)
            "absent.watereflection" -> waterReflection(src, f(fx, "position", t, 0.5f), time)
            "absent.warpdist", "absent.fractalwarp4", "absent.displacemap3", "absent.displacemaprad" ->
                warpNoise(src, fx, t, time)
            "absent.tilerotate2" -> tileTransform(src, fx, t, rotate = true)
            "absent.tileshift2" -> tileTransform(src, fx, t, rotate = false)
            "absent.hexshift" -> mosaic(src, f(fx, "size", t, 14f))
            "absent.crossglitch", "absent.glitchlines", "absent.glitchpixel",
            "absent.glitchrand", "absent.glitchvhs", "absent.newoffsetglitch", "absent.rgbglitch" ->
                glitchShift(src, fx, t, time, rgbSplit = id == "absent.rgbglitch" || id == "absent.glitchvhs")
            "absent.vrcombined", "absent.vrcombinednew", "absent.vrplayer" -> opticComp(src, 0.25f)

            // --- Transform & Repeat ---
            "absent.transform" -> rasterTransform(src, fx, t)
            "absent.cornerpin3", "absent.cornerpin4" -> cornerPinApprox(src, fx, t)
            "absent.grid" -> repeatGrid(src, i(fx, "count", t, 3).coerceIn(2, 6))
            "absent.line" -> repeatLine(src, i(fx, "count", t, 4).coerceIn(2, 8), f(fx, "angle", t, 0f))
            "absent.path", "absent.scatter" -> repeatScatter(src, i(fx, "count", t, 5).coerceIn(2, 10))
            "absent.radial" -> repeatRadial(src, i(fx, "count", t, 6).coerceIn(2, 12))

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
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val samples = 9
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = (255 / samples).coerceAtLeast(24) }
        val m = Matrix()
        for (k in 0 until samples) {
            val sc = 1f + (k.toFloat() / (samples - 1)) * s * 0.45f
            m.setScale(sc, sc, cx, cy)
            c.drawBitmap(src, m, p)
        }
        return out
    }

    private fun directionalMix(src: Bitmap, strength: Float, angleDeg: Float, rgb: Boolean): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val rad = Math.toRadians(angleDeg.toDouble())
        val dx = cos(rad).toFloat() * strength.coerceIn(1f, 36f)
        val dy = sin(rad).toFloat() * strength.coerceIn(1f, 36f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 42 }
        for (k in -4..4) {
            val frac = k / 4f
            if (rgb) {
                val cm = if (k < 0) floatArrayOf(1f,0f,0f,0f,0f, 0f,0f,0f,0f,0f, 0f,0f,0f,0f,0f, 0f,0f,0f,1f,0f)
                else if (k > 0) floatArrayOf(0f,0f,0f,0f,0f, 0f,0f,0f,0f,0f, 0f,0f,1f,0f,0f, 0f,0f,0f,1f,0f)
                else floatArrayOf(0f,0f,0f,0f,0f, 0f,1f,0f,0f,0f, 0f,0f,0f,0f,0f, 0f,0f,0f,1f,0f)
                p.colorFilter = ColorMatrixColorFilter(ColorMatrix(cm))
                p.xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
                p.alpha = 95
            }
            c.drawBitmap(src, dx * frac, dy * frac, p)
        }
        return out
    }

    private fun vortexBlur(src: Bitmap, fx: XmlNode, t: Float, chromatic: Boolean): Bitmap {
        val angle = f(fx, "strength", t, 0.15f) * 35f
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val cx = src.width * 0.5f; val cy = src.height * 0.5f
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = if (chromatic) 100 else 50 }
        val m = Matrix()
        for (k in -3..3) {
            m.setRotate(k * angle * 0.2f, cx, cy)
            if (chromatic) {
                val cm = when {
                    k < 0 -> floatArrayOf(1f,0f,0f,0f,0f, 0f,0.2f,0f,0f,0f, 0f,0f,0f,0f,0f, 0f,0f,0f,1f,0f)
                    k > 0 -> floatArrayOf(0f,0f,0f,0f,0f, 0f,0.2f,0f,0f,0f, 0f,0f,1f,0f,0f, 0f,0f,0f,1f,0f)
                    else -> floatArrayOf(0f,0f,0f,0f,0f, 0f,1f,0f,0f,0f, 0f,0f,0f,0f,0f, 0f,0f,0f,1f,0f)
                }
                p.colorFilter = ColorMatrixColorFilter(ColorMatrix(cm))
                p.xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
            }
            c.drawBitmap(src, m, p)
        }
        return out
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
        val ox = (cos(rad) * amount.coerceIn(-40f, 40f)).roundToInt()
        val oy = (sin(rad) * amount.coerceIn(-40f, 40f)).roundToInt()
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
        val c = Canvas(out); c.drawBitmap(src, 0f, 0f, null)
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

    private fun glowVariant(src: Bitmap, fx: XmlNode, t: Float, dark: Boolean): Bitmap {
        val r = (f(fx, "radius", t, 0.25f) * 48f).roundToInt().coerceIn(2, 24)
        val blur = SoftwareEffects.boxBlurPublic(src, r, 2)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            alpha = (f(fx, "intensity", t, 0.8f) * 200f).roundToInt().coerceIn(40, 255)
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
            alpha = 48
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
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
        val a = min(fadeIn, fadeOut).coerceIn(0.05f, 1f)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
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
        val end = f(fx, "end", t, 0.75f).coerceIn(0f, 1f)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out); c.drawBitmap(src, 0f, 0f, null)
        val cutX = src.width * end
        c.drawRect(cutX, 0f, src.width.toFloat(), src.height.toFloat(), Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
        if (burn) {
            c.drawRect((cutX - 10f).coerceAtLeast(0f), 0f, cutX, src.height.toFloat(), Paint().apply {
                color = 0xFFFF6600.toInt(); xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            })
        }
        return out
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

    private fun edgeStylize(src: Bitmap, fx: XmlNode, t: Float, glow: Boolean): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val tint = col(fx, "color", t, 0xFF00EEFF.toInt())
        val tr = Color.red(tint); val tg = Color.green(tint); val tb = Color.blue(tint)
        fun lum(p: Int) = ((p ushr 16) and 0xFF) * 0.3f + ((p ushr 8) and 0xFF) * 0.59f + (p and 0xFF) * 0.11f
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val gx = abs(lum(pix[y * w + x + 1]) - lum(pix[y * w + x - 1]))
            val gy = abs(lum(pix[(y + 1) * w + x]) - lum(pix[(y - 1) * w + x]))
            val e = ((gx + gy) * 1.8f).coerceIn(0f, 255f) / 255f
            val a = Color.alpha(pix[y * w + x])
            out[y * w + x] = if (glow) Color.argb(a, (e * tr).roundToInt(), (e * tg).roundToInt(), (e * tb).roundToInt())
            else Color.argb(a, (e * 255f).roundToInt(), (e * 255f).roundToInt(), (e * 255f).roundToInt())
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun halftoneCmyk(src: Bitmap, size: Float): Bitmap {
        val cell = size.coerceIn(4f, 24f)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out); c.drawColor(Color.WHITE)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        var y = 0f
        while (y < src.height) {
            var x = 0f
            while (x < src.width) {
                val px = src.getPixel(x.toInt().coerceIn(0, src.width - 1), y.toInt().coerceIn(0, src.height - 1))
                val r = Color.red(px) / 255f; val g = Color.green(px) / 255f; val bl = Color.blue(px) / 255f
                p.color = Color.argb(180, 0, 200, 255); c.drawCircle(x, y, cell * 0.45f * (1f - r), p)
                p.color = Color.argb(180, 255, 0, 180); c.drawCircle(x + 2f, y + 1f, cell * 0.45f * (1f - g), p)
                p.color = Color.argb(180, 255, 220, 0); c.drawCircle(x + 1f, y + 2f, cell * 0.45f * (1f - bl), p)
                x += cell
            }
            y += cell
        }
        return out
    }

    private fun pixelSort(src: Bitmap, threshold: Float): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val cut = (threshold.coerceIn(0f, 1f) * 255f).toInt()
        for (y in 0 until h) {
            var x = 0
            while (x < w) {
                val l = ((pix[y * w + x] ushr 16) and 0xFF)
                if (l > cut) {
                    val start = x
                    while (x < w && ((pix[y * w + x] ushr 16) and 0xFF) > cut) x++
                    if (x - start > 3) pix.sort(y * w + start, y * w + x)
                } else x++
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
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
        val amp = f(fx, "strength", t, f(fx, "magnitude", t, 8f)).coerceIn(0f, 40f)
        val freq = f(fx, "spacing", t, 24f).coerceAtLeast(4f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val sx = (x + sin(y / freq + time * 3f) * amp).roundToInt().coerceIn(0, w - 1)
            val sy = (y + cos(x / freq + time * 2.5f) * amp * 0.5f).roundToInt().coerceIn(0, h - 1)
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

    private fun warpNoise(src: Bitmap, fx: XmlNode, t: Float, time: Float): Bitmap =
        waveRipple(src, fx, t, time * 0.7f)

    private fun tileTransform(src: Bitmap, fx: XmlNode, t: Float, rotate: Boolean): Bitmap {
        val amount = f(fx, "amount", t, 6f).coerceIn(2f, 16f)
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
                    val shift = if (row % 2 == 0) cw * 0.25f else -cw * 0.25f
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
        val strength = f(fx, "strength", t, 0.3f).coerceIn(0.05f, 1f)
        val bandH = max(4, h / 18)
        for (y in 0 until h) {
            val band = y / bandH
            val n = sin(band * 17.3f + floor(time * 8f) * 3.1f)
            val shift = if (abs(n) > 0.45f) (n * strength * w * 0.12f).roundToInt() else 0
            val split = if (rgbSplit && shift != 0) 6 else 0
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

    private fun cornerPinApprox(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val sc = f(fx, "scale", t, 0.85f).coerceIn(0.2f, 2f)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val m = Matrix().apply { setScale(sc, sc, src.width * 0.5f, src.height * 0.5f) }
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

    private fun repeatRadial(src: Bitmap, count: Int): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val m = Matrix()
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 180 }
        val cx = src.width * 0.5f; val cy = src.height * 0.5f
        for (k in 0 until count) {
            m.setRotate(k * (360f / count), cx, cy)
            c.drawBitmap(src, m, p)
        }
        return out
    }
}
