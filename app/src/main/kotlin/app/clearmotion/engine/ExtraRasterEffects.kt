package app.clearmotion.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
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

internal object ExtraRasterEffects {
    private fun f(fx: XmlNode, name: String, t: Float, def: Float): Float = SoftwareEffects.propFloat(fx, name, t, def)
    private fun v2(fx: XmlNode, name: String, t: Float, dx: Float, dy: Float): Pair<Float, Float> = SoftwareEffects.propVec2(fx, name, t, dx, dy)
    private fun b(fx: XmlNode, name: String, t: Float, def: Boolean): Boolean = SoftwareEffects.propBool(fx, name, t, def)
    private fun col(fx: XmlNode, name: String, t: Float, def: Int): Int = SoftwareEffects.propColor(fx, name, t, def)

    fun apply(id: String, src: Bitmap, fx: XmlNode, t: Float, timeMs: Double): Bitmap? {
        val time = (timeMs / 1000.0).toFloat()
        return when (id) {
            "absent.colorbalance" -> colorBalance(src, fx, t)
            "absent.dissolve" -> dissolve(src, fx, t)
            "absent.duotone" -> duotone(src, fx, t)
            "absent.edgedetect" -> edgeDetect(src, fx, t)
            "absent.emboss" -> emboss(src, fx, t)
            "absent.filmgrain" -> filmGrain(src, fx, t, time)
            "absent.glitch" -> blockGlitch(src, fx, t, time)
            "absent.kaleidoscope" -> kaleidoscope(src, fx, t)
            "absent.lensflare" -> lensFlare(src, fx, t)
            "absent.levels" -> levels(src, fx, t)
            "absent.noisedisplace" -> noiseDisplace(src, fx, t, time)
            "absent.ripple" -> ripple(src, fx, t, time)
            "absent.sharpen" -> sharpen(src, f(fx, "amount", t, 1f), f(fx, "radius", t, 1f))
            "absent.static" -> staticNoise(src, fx, t, time)
            "absent.tile" -> tileWrap(src, fx, t)
            "absent.twirl" -> twirl(src, fx, t)
            "absent.wavewarp" -> waveWarp(src, fx, t, time)
            else -> null
        }
    }

    private fun hash(x: Float, y: Float): Float {
        val n = sin(x * 12.9898f + y * 78.233f) * 43758.5453f
        return n - floor(n)
    }

    private fun colorBalance(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val shadows = col(fx, "shadows", t, 0xFF808080.toInt())
        val midtones = col(fx, "midtones", t, 0xFF808080.toInt())
        val highlights = col(fx, "highlights", t, 0xFF808080.toInt())
        val amount = f(fx, "amount", t, 0.5f).coerceIn(0f, 2f)
        val sr = ((Color.red(shadows) - 128) * 1.4f)
        val sg = ((Color.green(shadows) - 128) * 1.4f)
        val sb = ((Color.blue(shadows) - 128) * 1.4f)
        val mr = ((Color.red(midtones) - 128) * 1.4f)
        val mg = ((Color.green(midtones) - 128) * 1.4f)
        val mb = ((Color.blue(midtones) - 128) * 1.4f)
        val hr = ((Color.red(highlights) - 128) * 1.4f)
        val hg = ((Color.green(highlights) - 128) * 1.4f)
        val hb = ((Color.blue(highlights) - 128) * 1.4f)

        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        for (i in pix.indices) {
            val p = pix[i]
            val a = p and 0xFF000000.toInt()
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val bl = p and 0xFF
            val lum = (r * 0.2126f + g * 0.7152f + bl * 0.0722f) / 255f
            val sw = (1f - lum * 2f).coerceIn(0f, 1f)
            val mw = (1f - abs(lum - 0.5f) * 2f).coerceIn(0f, 1f)
            val hw = ((lum - 0.5f) * 2f).coerceIn(0f, 1f)
            val nr = (r + (sr * sw + mr * mw + hr * hw) * amount).roundToInt().coerceIn(0, 255)
            val ng = (g + (sg * sw + mg * mw + hg * hw) * amount).roundToInt().coerceIn(0, 255)
            val nb = (bl + (sb * sw + mb * mw + hb * hw) * amount).roundToInt().coerceIn(0, 255)
            pix[i] = a or (nr shl 16) or (ng shl 8) or nb
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun dissolve(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val progress = f(fx, "progress", t, 0.5f).coerceIn(0f, 1f)
        val grain = f(fx, "grain", t, 6f).coerceAtLeast(1f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val gInt = grain.roundToInt().coerceAtLeast(1)
        for (y in 0 until h) {
            val gy = (y / gInt).toFloat()
            for (x in 0 until w) {
                val gx = (x / gInt).toFloat()
                if (hash(gx, gy) < progress) pix[y * w + x] = 0
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun duotone(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val contrast = f(fx, "contrast", t, 1f).coerceIn(0.1f, 4f)
        val amount = f(fx, "amount", t, 1f).coerceIn(0f, 1f)
        val c1 = col(fx, "color1", t, 0xFF000000.toInt())
        val c2 = col(fx, "color2", t, 0xFFFFFFFF.toInt())
        val r1 = Color.red(c1); val g1 = Color.green(c1); val b1 = Color.blue(c1)
        val r2 = Color.red(c2); val g2 = Color.green(c2); val b2 = Color.blue(c2)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        for (i in pix.indices) {
            val p = pix[i]
            val a = p and 0xFF000000.toInt()
            val sr = (p ushr 16) and 0xFF
            val sg = (p ushr 8) and 0xFF
            val sb = p and 0xFF
            val rawLum = (sr * 0.2126f + sg * 0.7152f + sb * 0.0722f) / 255f
            val lum = ((rawLum - 0.5f) * contrast + 0.5f).coerceIn(0f, 1f)
            val dr = r1 + (r2 - r1) * lum
            val dg = g1 + (g2 - g1) * lum
            val db = b1 + (b2 - b1) * lum
            val or = (sr + (dr - sr) * amount).roundToInt().coerceIn(0, 255)
            val og = (sg + (dg - sg) * amount).roundToInt().coerceIn(0, 255)
            val ob = (sb + (db - sb) * amount).roundToInt().coerceIn(0, 255)
            pix[i] = a or (or shl 16) or (og shl 8) or ob
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun edgeDetect(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val strength = f(fx, "strength", t, 2f).coerceIn(0.1f, 8f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        fun lum(p: Int) = ((p ushr 16) and 0xFF) * 0.299f + ((p ushr 8) and 0xFF) * 0.587f + (p and 0xFF) * 0.114f
        for (y in 0 until h) {
            val ym = (y - 1).coerceAtLeast(0)
            val yp = (y + 1).coerceAtMost(h - 1)
            for (x in 0 until w) {
                val xm = (x - 1).coerceAtLeast(0)
                val xp = (x + 1).coerceAtMost(w - 1)
                val tl = lum(pix[ym * w + xm]); val tm = lum(pix[ym * w + x]); val tr = lum(pix[ym * w + xp])
                val ml = lum(pix[y * w + xm]); val mr = lum(pix[y * w + xp])
                val bl = lum(pix[yp * w + xm]); val bm = lum(pix[yp * w + x]); val br = lum(pix[yp * w + xp])
                val gx = -tl + tr - 2f * ml + 2f * mr - bl + br
                val gy = -tl - 2f * tm - tr + bl + 2f * bm + br
                val e = (hypot(gx, gy) * strength * 0.5f).roundToInt().coerceIn(0, 255)
                val a = pix[y * w + x] and 0xFF000000.toInt()
                out[y * w + x] = a or (e shl 16) or (e shl 8) or e
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun emboss(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val rad = Math.toRadians(f(fx, "angle", t, 45f).toDouble())
        val strength = f(fx, "strength", t, 1f).coerceIn(0.1f, 5f)
        val dx = cos(rad).toFloat().roundToInt().coerceIn(-2, 2).let { if (it == 0) 1 else it }
        val dy = sin(rad).toFloat().roundToInt().coerceIn(-2, 2).let { if (it == 0) 1 else it }
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            val p1 = pix[y * w + x]
            val p2 = pix[(y - dy).coerceIn(0, h - 1) * w + (x - dx).coerceIn(0, w - 1)]
            val r = (128 + (((p1 ushr 16) and 0xFF) - ((p2 ushr 16) and 0xFF)) * strength * 1.5f).roundToInt().coerceIn(0, 255)
            val g = (128 + (((p1 ushr 8) and 0xFF) - ((p2 ushr 8) and 0xFF)) * strength * 1.5f).roundToInt().coerceIn(0, 255)
            val bl = (128 + ((p1 and 0xFF) - (p2 and 0xFF)) * strength * 1.5f).roundToInt().coerceIn(0, 255)
            val lum = (r * 0.3f + g * 0.59f + bl * 0.11f).roundToInt().coerceIn(0, 255)
            out[y * w + x] = (p1 and 0xFF000000.toInt()) or (lum shl 16) or (lum shl 8) or lum
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun filmGrain(src: Bitmap, fx: XmlNode, t: Float, time: Float): Bitmap {
        val amount = f(fx, "amount", t, 0.5f).coerceIn(0f, 2f)
        val grainSize = f(fx, "grainSize", t, 4f).roundToInt().coerceIn(1, 24)
        val speed = f(fx, "speed", t, 1f)
        val seed = floor(time * 24f * speed)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val amp = amount * 58f
        for (y in 0 until h) {
            val gy = (y / grainSize).toFloat()
            for (x in 0 until w) {
                val p = pix[y * w + x]
                val a = p and 0xFF000000.toInt()
                if (a == 0) continue
                val n = (hash((x / grainSize).toFloat() + seed * 13.7f, gy + seed * 5.3f) - 0.5f) * amp
                val r = (((p ushr 16) and 0xFF) + n).roundToInt().coerceIn(0, 255)
                val g = (((p ushr 8) and 0xFF) + n).roundToInt().coerceIn(0, 255)
                val bl = ((p and 0xFF) + n).roundToInt().coerceIn(0, 255)
                pix[y * w + x] = a or (r shl 16) or (g shl 8) or bl
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun blockGlitch(src: Bitmap, fx: XmlNode, t: Float, time: Float): Bitmap {
        val intensity = f(fx, "intensity", t, 0.5f).coerceIn(0f, 2f)
        val bh = f(fx, "blockHeight", t, 20f).roundToInt().coerceIn(4, 120)
        val seed = f(fx, "seed", t, 0f) + floor(time * 12f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val split = (intensity * 10f).roundToInt().coerceIn(1, 24)
        for (y in 0 until h) {
            val band = (y / bh).toFloat()
            val hVal = hash(band, seed + 1.3f)
            val shift = if (hVal > 0.45f) ((hVal - 0.72f) * intensity * w * 0.28f).roundToInt() else 0
            val row = y * w
            for (x in 0 until w) {
                val rp = pix[row + (x + shift - split).coerceIn(0, w - 1)]
                val gp = pix[row + (x + shift).coerceIn(0, w - 1)]
                val bp = pix[row + (x + shift + split).coerceIn(0, w - 1)]
                out[row + x] = (gp and 0xFF000000.toInt()) or (rp and 0x00FF0000) or (gp and 0x0000FF00) or (bp and 0x000000FF)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun kaleidoscope(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val (cxN, cyN) = v2(fx, "center", t, 0.5f, 0.5f)
        val segments = f(fx, "segments", t, 6f).roundToInt().coerceIn(2, 24)
        val angleOff = Math.toRadians(f(fx, "angle", t, 0f).toDouble()).toFloat()
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val cx = cxN * w; val cy = cyN * h
        val sector = (2.0 * PI / segments).toFloat()
        for (y in 0 until h) for (x in 0 until w) {
            val dx = x - cx; val dy = y - cy
            val r = hypot(dx, dy)
            var a = (atan2(dy, dx) + angleOff) % (2f * PI.toFloat())
            if (a < 0f) a += 2f * PI.toFloat()
            var inSeg = a % sector
            if (inSeg > sector * 0.5f) inSeg = sector - inSeg
            val sx = (cx + cos(inSeg) * r).roundToInt().coerceIn(0, w - 1)
            val sy = (cy + sin(inSeg) * r).roundToInt().coerceIn(0, h - 1)
            out[y * w + x] = pix[sy * w + sx]
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun lensFlare(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val (cxN, cyN) = v2(fx, "center", t, 0.3f, 0.3f)
        val radius = f(fx, "radius", t, 0.25f).coerceIn(0.05f, 1.5f)
        val bright = f(fx, "brightness", t, 1f).coerceIn(0f, 3f)
        val flareColor = col(fx, "color", t, 0xFFFFE0B0.toInt())
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        val fxX = cxN * src.width; val fxY = cyN * src.height
        val r = radius * max(src.width, src.height)
        val aCore = (bright * 220f).roundToInt().coerceIn(0, 255)
        val aMid = (bright * 130f).roundToInt().coerceIn(0, 255)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                fxX, fxY, r.coerceAtLeast(4f),
                intArrayOf(
                    Color.argb(aCore, 255, 255, 255),
                    Color.argb(aMid, Color.red(flareColor), Color.green(flareColor), Color.blue(flareColor)),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.35f, 1f),
                Shader.TileMode.CLAMP,
            )
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }
        c.drawCircle(fxX, fxY, r, p)
        // Secondary anamorphic streak + ghost reflection
        val streak = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((bright * 140f).roundToInt().coerceIn(0, 255), Color.red(flareColor), Color.green(flareColor), Color.blue(flareColor))
            strokeWidth = max(3f, r * 0.06f)
            strokeCap = Paint.Cap.ROUND
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }
        c.drawLine(fxX - r * 1.1f, fxY, fxX + r * 1.1f, fxY, streak)
        val gx = src.width - fxX; val gy = src.height - fxY
        val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((bright * 75f).roundToInt().coerceIn(0, 255), 110, 190, 255)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }
        c.drawCircle((fxX + gx) * 0.5f + (gx - fxX) * 0.25f, (fxY + gy) * 0.5f + (gy - fxY) * 0.25f, r * 0.28f, gp)
        return out
    }

    private fun levels(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val inBlack = f(fx, "inBlack", t, 0.1f).coerceIn(0f, 0.98f)
        val inWhite = f(fx, "inWhite", t, 0.85f).coerceIn(inBlack + 0.02f, 1f)
        val gamma = f(fx, "gamma", t, 1f).coerceIn(0.1f, 5f)
        val outBlack = f(fx, "outBlack", t, 0f).coerceIn(0f, 1f)
        val outWhite = f(fx, "outWhite", t, 1f).coerceIn(0f, 1f)
        val lut = IntArray(256) { i ->
            val v = i / 255f
            val norm = ((v - inBlack) / (inWhite - inBlack)).coerceIn(0f, 1f)
            val gam = norm.pow(1f / gamma)
            val outV = outBlack + gam * (outWhite - outBlack)
            (outV * 255f).roundToInt().coerceIn(0, 255)
        }
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        for (i in pix.indices) {
            val p = pix[i]
            pix[i] = (p and 0xFF000000.toInt()) or
                (lut[(p ushr 16) and 0xFF] shl 16) or
                (lut[(p ushr 8) and 0xFF] shl 8) or
                lut[p and 0xFF]
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun noiseDisplace(src: Bitmap, fx: XmlNode, t: Float, time: Float): Bitmap {
        val amount = f(fx, "amount", t, 30f).coerceIn(-120f, 120f)
        val scale = f(fx, "scale", t, 100f).coerceIn(4f, 400f)
        val speed = f(fx, "speed", t, 1f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val phase = time * speed * 2f
        val invS = 2f * PI.toFloat() / scale
        for (y in 0 until h) for (x in 0 until w) {
            val dx = sin(y * invS + phase) * cos(x * invS * 0.7f - phase) * amount
            val dy = cos(x * invS + phase * 1.1f) * sin(y * invS * 0.7f + phase) * amount
            val sx = (x + dx).roundToInt().coerceIn(0, w - 1)
            val sy = (y + dy).roundToInt().coerceIn(0, h - 1)
            out[y * w + x] = pix[sy * w + sx]
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun ripple(src: Bitmap, fx: XmlNode, t: Float, time: Float): Bitmap {
        val (cxN, cyN) = v2(fx, "center", t, 0.5f, 0.5f)
        val amp = f(fx, "amplitude", t, 20f).coerceIn(-80f, 80f)
        val wavelength = f(fx, "wavelength", t, 30f).coerceAtLeast(4f)
        val speed = f(fx, "speed", t, 2f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val cx = cxN * w; val cy = cyN * h
        val freq = 2f * PI.toFloat() / wavelength
        for (y in 0 until h) for (x in 0 until w) {
            val dx = x - cx; val dy = y - cy
            val d = hypot(dx, dy)
            val off = if (d > 0.5f) sin(d * freq - time * speed * 4f) * amp / (1f + d * 0.006f) else 0f
            val sx = if (d > 0.5f) (x + (dx / d) * off).roundToInt().coerceIn(0, w - 1) else x
            val sy = if (d > 0.5f) (y + (dy / d) * off).roundToInt().coerceIn(0, h - 1) else y
            out[y * w + x] = pix[sy * w + sx]
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun sharpen(src: Bitmap, amount: Float, radius: Float): Bitmap {
        val k = amount.coerceIn(0f, 4f)
        val r = radius.roundToInt().coerceIn(1, 6)
        val blur = SoftwareEffects.boxBlurPublic(src, r, 1)
        val w = src.width; val h = src.height
        val sPix = IntArray(w * h); val bPix = IntArray(w * h)
        src.getPixels(sPix, 0, w, 0, 0, w, h)
        blur.getPixels(bPix, 0, w, 0, 0, w, h)
        if (blur !== src) blur.recycle()
        for (i in sPix.indices) {
            val sp = sPix[i]; val bp = bPix[i]
            val a = sp and 0xFF000000.toInt()
            val nr = (((sp ushr 16) and 0xFF) + (((sp ushr 16) and 0xFF) - ((bp ushr 16) and 0xFF)) * k).roundToInt().coerceIn(0, 255)
            val ng = (((sp ushr 8) and 0xFF) + (((sp ushr 8) and 0xFF) - ((bp ushr 8) and 0xFF)) * k).roundToInt().coerceIn(0, 255)
            val nb = ((sp and 0xFF) + ((sp and 0xFF) - (bp and 0xFF)) * k).roundToInt().coerceIn(0, 255)
            sPix[i] = a or (nr shl 16) or (ng shl 8) or nb
        }
        return Bitmap.createBitmap(sPix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun staticNoise(src: Bitmap, fx: XmlNode, t: Float, time: Float): Bitmap {
        val amount = f(fx, "amount", t, 0.4f).coerceIn(0f, 1f)
        val grain = f(fx, "grain", t, 2f).roundToInt().coerceIn(1, 16)
        val seed = floor(time * 24f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        for (y in 0 until h) {
            val gy = (y / grain).toFloat()
            for (x in 0 until w) {
                val p = pix[y * w + x]
                val a = p and 0xFF000000.toInt()
                if (a == 0) continue
                val n = hash((x / grain).toFloat() + seed * 7.1f, gy + seed * 11.9f) * 255f
                val r = (((p ushr 16) and 0xFF) * (1f - amount) + n * amount).roundToInt().coerceIn(0, 255)
                val g = (((p ushr 8) and 0xFF) * (1f - amount) + n * amount).roundToInt().coerceIn(0, 255)
                val bl = ((p and 0xFF) * (1f - amount) + n * amount).roundToInt().coerceIn(0, 255)
                pix[y * w + x] = a or (r shl 16) or (g shl 8) or bl
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun tileWrap(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val scale = f(fx, "scale", t, 0.5f).coerceIn(0.1f, 4f)
        val (ox, oy) = v2(fx, "offset", t, 0f, 0f)
        val mirror = b(fx, "mirror", t, false)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val invScale = 1f / scale
        for (y in 0 until h) for (x in 0 until w) {
            val tx = (x.toFloat() / w) * invScale + ox / 1000f
            val ty = (y.toFloat() / h) * invScale + oy / 1000f
            val bx = floor(tx).toInt()
            val by = floor(ty).toInt()
            var u = tx - bx
            var v = ty - by
            if (mirror) {
                if ((bx and 1) != 0) u = 1f - u
                if ((by and 1) != 0) v = 1f - v
            }
            val sx = (u * w).roundToInt().coerceIn(0, w - 1)
            val sy = (v * h).roundToInt().coerceIn(0, h - 1)
            out[y * w + x] = pix[sy * w + sx]
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun twirl(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val (cxN, cyN) = v2(fx, "center", t, 0.5f, 0.5f)
        val radius = f(fx, "radius", t, 0.25f).coerceAtLeast(0.02f)
        val angleRad = Math.toRadians(f(fx, "angle", t, 180f).toDouble()).toFloat()
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val cx = cxN * w; val cy = cyN * h
        val rMax = radius * min(w, h)
        for (y in 0 until h) for (x in 0 until w) {
            val dx = x - cx; val dy = y - cy
            val d = hypot(dx, dy)
            val ang = if (d < rMax) angleRad * (1f - d / rMax) else 0f
            val cs = cos(ang); val sn = sin(ang)
            val sx = (cx + dx * cs - dy * sn).roundToInt().coerceIn(0, w - 1)
            val sy = (cy + dx * sn + dy * cs).roundToInt().coerceIn(0, h - 1)
            out[y * w + x] = pix[sy * w + sx]
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun waveWarp(src: Bitmap, fx: XmlNode, t: Float, time: Float): Bitmap {
        val amp = f(fx, "amplitude", t, 15f).coerceIn(-100f, 100f)
        val wavelength = f(fx, "wavelength", t, 100f).coerceAtLeast(6f)
        val rad = Math.toRadians(f(fx, "direction", t, 0f).toDouble())
        val speed = f(fx, "speed", t, 1f)
        val cs = cos(rad).toFloat(); val sn = sin(rad).toFloat()
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val freq = 2f * PI.toFloat() / wavelength
        for (y in 0 until h) for (x in 0 until w) {
            val along = (x - w * 0.5f) * cs + (y - h * 0.5f) * sn
            val wave = sin(along * freq + time * speed * 4f) * amp
            val sx = (x - sn * wave).roundToInt().coerceIn(0, w - 1)
            val sy = (y + cs * wave).roundToInt().coerceIn(0, h - 1)
            out[y * w + x] = pix[sy * w + sx]
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }
}
