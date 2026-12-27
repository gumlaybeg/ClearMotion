package app.absentmotion.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import app.absentmotion.model.XmlNode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

internal object ExtendedEffects {
    fun apply(id: String, src: Bitmap, fx: XmlNode, t: Float, timeMs: Double): Bitmap? = when (id) {
        "absent.innerblur" -> applyInnerBlur(src, fx, t)
        "absent.chromaticvortexblur" -> applyChromaticVortexBlur(src, fx, t)
        "absent.streaks" -> applyLinearStreaks(src, fx, t)
        "absent.streaksspin" -> applySpinStreaks(src, fx, t)
        "absent.streakszoom" -> applyZoomStreaks(src, fx, t)
        "absent.cartoon" -> applyCartoon(src, fx, t)
        "absent.rgbgamma" -> applyRgbGamma(src, fx, t)
        "absent.lightglow" -> applyLightGlow(src, fx, t)
        "absent.longshadow2new" -> applyLongShadow(src, fx, t)
        "absent.strokecolor" -> applyStrokeColor(src, fx, t)
        "absent.innerglow" -> applyInnerGlow(src, fx, t)
        "absent.glinty" -> applyStarGlint(src, fx, t, timeMs)
        "absent.mattefringe" -> applyMatteFringe(src, fx, t)
        "absent.bendwarp" -> applyBendWarp(src, fx, t)
        "absent.wavewarp2" -> applyWaveWarp2(src, fx, t)
        "absent.refractionwarp" -> applyRefractionWarp(src, fx, t, timeMs)
        "absent.hardglitch" -> applyHardGlitch(src, fx, t, timeMs)
        "absent.glitchscatter" -> applyGlitchScatter(src, fx, t, timeMs)
        "absent.vcr" -> applyVcr(src, fx, t, timeMs)
        "absent.vhsnoise" -> applyVhsNoise(src, fx, t, timeMs)
        "absent.vhstape" -> applyVhsTape(src, fx, t, timeMs)
        "absent.dith" -> applyDither(src, fx, t)
        "absent.pixelexplosion" -> applyPixelExplosion(src, fx, t, timeMs)
        "absent.fake3d" -> applyFake3d(src, fx, t)
        "absent.shadedlight" -> applyShadedLight(src, fx, t)
        "absent.repeat" -> applyRepeat(src, fx, t)
        "absent.timequant" -> src
        "absent.objectevo" -> src
        "absent.vshake", "absent.vshakenew" -> src
        else -> null
    }

    private fun applyInnerBlur(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val s = SoftwareEffects.propFloat(fx, "strength", t, SoftwareEffects.propFloat(fx, "radius", t, 0.2f))
        val radius = (s * min(src.width, src.height) * 0.08f).roundToInt().coerceIn(0, 24)
        if (radius <= 0) return src
        val blurred = SoftwareEffects.boxBlurPublic(src, radius, passes = 2)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(blurred, 0f, 0f, null)
        val mask = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
        c.drawBitmap(src, 0f, 0f, mask)
        if (blurred !== src) blurred.recycle()
        return out
    }

    private fun applyChromaticVortexBlur(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val strength = SoftwareEffects.propFloat(fx, "strength", t, SoftwareEffects.propFloat(fx, "amount", t, 0.12f)).coerceIn(0f, 1.5f)
        val angleDeg = (strength * 32f).coerceIn(2f, 40f)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val cx = src.width * 0.5f
        val cy = src.height * 0.5f
        val channels = listOf(
            ColorMatrix(floatArrayOf(1f,0f,0f,0f,0f, 0f,0f,0f,0f,0f, 0f,0f,0f,0f,0f, 0f,0f,0f,1f,0f)) to -angleDeg * 0.4f,
            ColorMatrix(floatArrayOf(0f,0f,0f,0f,0f, 0f,1f,0f,0f,0f, 0f,0f,0f,0f,0f, 0f,0f,0f,1f,0f)) to 0f,
            ColorMatrix(floatArrayOf(0f,0f,0f,0f,0f, 0f,0f,0f,0f,0f, 0f,0f,1f,0f,0f, 0f,0f,0f,1f,0f)) to angleDeg * 0.4f,
        )
        val m = Matrix()
        for ((cm, shift) in channels) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(cm)
                alpha = 90
                xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
            }
            for (s in -2..2) {
                m.reset()
                m.setRotate(shift + s * angleDeg * 0.18f, cx, cy)
                c.drawBitmap(src, m, paint)
            }
        }
        return out
    }

    private fun applyLinearStreaks(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val strength = SoftwareEffects.propFloat(fx, "strength", t, 0.2f).coerceAtLeast(0.01f)
        val angle = Math.toRadians(SoftwareEffects.propFloat(fx, "angle", t, 0f).toDouble())
        val alpha = SoftwareEffects.propFloat(fx, "alpha", t, 0.7f).coerceIn(0f, 1f)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        val len = strength * max(src.width, src.height) * 0.18f
        val dx = cos(angle).toFloat() * len
        val dy = sin(angle).toFloat() * len
        val samples = 10
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.alpha = (alpha * 110f / samples * 2.5f).roundToInt().coerceIn(8, 120)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        for (i in 1..samples) {
            val f = i.toFloat() / samples
            c.drawBitmap(src, dx * f, dy * f, p)
            c.drawBitmap(src, -dx * f, -dy * f, p)
        }
        return out
    }

    private fun applySpinStreaks(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val angleDeg = SoftwareEffects.propFloat(fx, "angle", t, 18f).coerceIn(1f, 90f)
        val alpha = SoftwareEffects.propFloat(fx, "alpha", t, 0.7f).coerceIn(0f, 1f)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        val cx = src.width * 0.5f; val cy = src.height * 0.5f
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.alpha = (alpha * 50f).roundToInt().coerceIn(8, 120)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        val m = Matrix()
        for (i in 1..6) {
            val f = i / 6f
            m.setRotate(angleDeg * f, cx, cy); c.drawBitmap(src, m, p)
            m.setRotate(-angleDeg * f, cx, cy); c.drawBitmap(src, m, p)
        }
        return out
    }

    private fun applyZoomStreaks(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val strength = SoftwareEffects.propFloat(fx, "strength", t, 0.25f).coerceIn(0.02f, 1.5f)
        val alpha = SoftwareEffects.propFloat(fx, "alpha", t, 0.75f).coerceIn(0f, 1f)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        val cx = src.width * 0.5f; val cy = src.height * 0.5f
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.alpha = (alpha * 55f).roundToInt().coerceIn(8, 120)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        val m = Matrix()
        for (i in 1..7) {
            val s = 1f + strength * 0.08f * i
            m.setScale(s, s, cx, cy)
            c.drawBitmap(src, m, p)
        }
        return out
    }

    private fun applyCartoon(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val levels = SoftwareEffects.propInt(fx, "levels", t, 5).coerceIn(2, 16)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val step = 255f / (levels - 1)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val p = pix[y * w + x]
                val a = p and 0xFF000000.toInt()
                if (a == 0) { out[y * w + x] = 0; continue }
                val pr = pix[y * w + (x + 1).coerceAtMost(w - 1)]
                val pd = pix[(y + 1).coerceAtMost(h - 1) * w + x]
                val lum = ((p ushr 16) and 0xFF) * 0.299f + ((p ushr 8) and 0xFF) * 0.587f + (p and 0xFF) * 0.114f
                val lumR = ((pr ushr 16) and 0xFF) * 0.299f + ((pr ushr 8) and 0xFF) * 0.587f + (pr and 0xFF) * 0.114f
                val lumD = ((pd ushr 16) and 0xFF) * 0.299f + ((pd ushr 8) and 0xFF) * 0.587f + (pd and 0xFF) * 0.114f
                if (abs(lum - lumR) + abs(lum - lumD) > 48f) {
                    out[y * w + x] = a
                } else {
                    val r = ((((p ushr 16) and 0xFF) / step).roundToInt() * step).roundToInt().coerceIn(0, 255)
                    val g = ((((p ushr 8) and 0xFF) / step).roundToInt() * step).roundToInt().coerceIn(0, 255)
                    val b = (((p and 0xFF) / step).roundToInt() * step).roundToInt().coerceIn(0, 255)
                    out[y * w + x] = a or (r shl 16) or (g shl 8) or b
                }
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyRgbGamma(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val gr = SoftwareEffects.propFloat(fx, "r", t, SoftwareEffects.propFloat(fx, "gammaR", t, 1f)).coerceIn(0.1f, 4f)
        val gg = SoftwareEffects.propFloat(fx, "g", t, SoftwareEffects.propFloat(fx, "gammaG", t, 1f)).coerceIn(0.1f, 4f)
        val gb = SoftwareEffects.propFloat(fx, "b", t, SoftwareEffects.propFloat(fx, "gammaB", t, 1f)).coerceIn(0.1f, 4f)
        val lr = IntArray(256) { ((it / 255f).pow(1f / gr) * 255f).roundToInt().coerceIn(0, 255) }
        val lg = IntArray(256) { ((it / 255f).pow(1f / gg) * 255f).roundToInt().coerceIn(0, 255) }
        val lb = IntArray(256) { ((it / 255f).pow(1f / gb) * 255f).roundToInt().coerceIn(0, 255) }
        val w = src.width; val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        for (i in pix.indices) {
            val p = pix[i]
            pix[i] = (p and 0xFF000000.toInt()) or (lr[(p ushr 16) and 0xFF] shl 16) or (lg[(p ushr 8) and 0xFF] shl 8) or lb[p and 0xFF]
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyLightGlow(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val radius = (SoftwareEffects.propFloat(fx, "radius", t, 0.25f) * 28f).roundToInt().coerceIn(2, 24)
        val alpha = SoftwareEffects.propFloat(fx, "alpha", t, 0.8f).coerceIn(0f, 1.5f)
        val tint = SoftwareEffects.propColor(fx, "color", t, 0xFFFFEEDD.toInt())
        val blur = SoftwareEffects.boxBlurPublic(src, radius, passes = 2)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.alpha = (alpha * 190f).roundToInt().coerceIn(0, 255)
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply {
                setScale(Color.red(tint) / 255f, Color.green(tint) / 255f, Color.blue(tint) / 255f, 1f)
            })
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        c.drawBitmap(blur, 0f, 0f, p)
        if (blur !== src) blur.recycle()
        return out
    }

    private fun applyLongShadow(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val size = SoftwareEffects.propFloat(fx, "size", t, 0.08f).coerceIn(0.01f, 0.6f)
        val angle = Math.toRadians(SoftwareEffects.propFloat(fx, "angle", t, 45f).toDouble())
        val alpha = SoftwareEffects.propFloat(fx, "alpha", t, 0.5f).coerceIn(0f, 1f)
        val c1 = SoftwareEffects.propColor(fx, "color1", t, 0xFF00FFFF.toInt())
        val c2 = SoftwareEffects.propColor(fx, "color2", t, 0xFFFF00FF.toInt())
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val dist = size * max(src.width, src.height)
        val steps = 18
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in steps downTo 1) {
            val f = i.toFloat() / steps
            val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * f).roundToInt()
            val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * f).roundToInt()
            val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * f).roundToInt()
            val a = ((1f - f * 0.65f) * alpha * 140f).roundToInt().coerceIn(0, 255)
            p.colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
                0f,0f,0f,0f,r.toFloat(), 0f,0f,0f,0f,g.toFloat(), 0f,0f,0f,0f,b.toFloat(), 0f,0f,0f,a / 255f,0f,
            )))
            c.drawBitmap(src, cos(angle).toFloat() * dist * f, sin(angle).toFloat() * dist * f, p)
        }
        c.drawBitmap(src, 0f, 0f, null)
        return out
    }

    private fun applyStrokeColor(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val color = SoftwareEffects.propColor(fx, "color", t, 0xFFFFFFFF.toInt())
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        c.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), Paint().apply {
            this.color = color
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        })
        return out
    }

    private fun applyInnerGlow(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val radius = (SoftwareEffects.propFloat(fx, "radius", t, 18f) * 0.25f).roundToInt().coerceIn(2, 18)
        val alpha = SoftwareEffects.propFloat(fx, "alpha", t, 0.75f).coerceIn(0f, 1f)
        val color = SoftwareEffects.propColor(fx, "color", t, 0xFFFFFFFF.toInt())
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        val r = hypot(src.width * 0.5f, src.height * 0.5f)
        val p = Paint().apply {
            shader = RadialGradient(
                src.width * 0.5f, src.height * 0.5f, r,
                intArrayOf(Color.TRANSPARENT, Color.argb((alpha * 220f).roundToInt(), Color.red(color), Color.green(color), Color.blue(color))),
                floatArrayOf((1f - radius / 24f).coerceIn(0.2f, 0.85f), 1f), Shader.TileMode.CLAMP,
            )
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
        c.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), p)
        return out
    }

    private fun applyStarGlint(src: Bitmap, fx: XmlNode, t: Float, timeMs: Double): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        val intensity = SoftwareEffects.propFloat(fx, "intensity", t, SoftwareEffects.propFloat(fx, "alpha", t, 0.8f)).coerceIn(0f, 2f)
        val color = SoftwareEffects.propColor(fx, "color", t, 0xFFFFFFFF.toInt())
        val time = (timeMs / 1000.0).toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.argb((intensity * 180f).roundToInt().coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
            strokeWidth = max(2f, src.width * 0.008f)
            strokeCap = Paint.Cap.ROUND
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }
        for (i in 0 until 6) {
            val fxPos = ((sin(i * 12.9898f) * 43758.5f).let { it - floor(it) }) * src.width
            val fyPos = ((sin(i * 78.233f) * 43758.5f).let { it - floor(it) }) * src.height
            val len = max(src.width, src.height) * 0.1f * (0.5f + 0.5f * abs(sin(time * 2.1f + i)))
            c.drawLine(fxPos - len, fyPos, fxPos + len, fyPos, p)
            c.drawLine(fxPos, fyPos - len, fxPos, fyPos + len, p)
        }
        return out
    }

    private fun applyMatteFringe(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val color = SoftwareEffects.propColor(fx, "color", t, 0xFFFFFFFF.toInt())
        val alpha = SoftwareEffects.propFloat(fx, "alpha", t, 0.8f).coerceIn(0f, 1f)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
                0f,0f,0f,0f,Color.red(color).toFloat(),
                0f,0f,0f,0f,Color.green(color).toFloat(),
                0f,0f,0f,0f,Color.blue(color).toFloat(),
                0f,0f,0f,alpha,0f,
            )))
        }
        val d = max(2f, min(src.width, src.height) * 0.012f)
        c.drawBitmap(src, -d, 0f, p); c.drawBitmap(src, d, 0f, p)
        c.drawBitmap(src, 0f, -d, p); c.drawBitmap(src, 0f, d, p)
        c.drawBitmap(src, 0f, 0f, null)
        return out
    }

    private fun applyBendWarp(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val bend = SoftwareEffects.propFloat(fx, "amount", t, SoftwareEffects.propFloat(fx, "bend", t, 0.25f)).coerceIn(-2f, 2f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        for (y in 0 until h) {
            val ny = y.toFloat() / h - 0.5f
            val shift = (ny * ny - 0.25f) * bend * w * 0.45f
            for (x in 0 until w) {
                val sx = (x - shift).roundToInt()
                if (sx in 0 until w) out[y * w + x] = pix[y * w + sx]
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyWaveWarp2(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val phase = SoftwareEffects.propFloat(fx, "phase", t, 0f)
        val angle = Math.toRadians(SoftwareEffects.propFloat(fx, "a1d", t, 0f).toDouble())
        val spacing = SoftwareEffects.propFloat(fx, "m1", t, 20f).coerceAtLeast(1f)
        val mag = SoftwareEffects.propFloat(fx, "m2", t, 4f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val cs = cos(angle).toFloat(); val sn = sin(angle).toFloat()
        val amp = mag * min(w, h) * 0.008f
        val freq = (spacing * 0.04f) * 2f * PI.toFloat()
        for (y in 0 until h) {
            val ny = y.toFloat() / h
            for (x in 0 until w) {
                val nx = x.toFloat() / w
                val proj = (nx - 0.5f) * cs + (ny - 0.5f) * sn
                val wave = sin(proj * freq + phase * 2f * PI.toFloat()) * amp
                val sx = (x - sn * wave).roundToInt().coerceIn(0, w - 1)
                val sy = (y + cs * wave).roundToInt().coerceIn(0, h - 1)
                out[y * w + x] = pix[sy * w + sx]
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyRefractionWarp(src: Bitmap, fx: XmlNode, t: Float, timeMs: Double): Bitmap {
        val intensity = SoftwareEffects.propFloat(fx, "intensity", t, 2.4f).coerceIn(0f, 15f)
        val freq = SoftwareEffects.propFloat(fx, "frequency", t, 6f).coerceIn(0.5f, 30f)
        val prog = SoftwareEffects.propFloat(fx, "PROGRESS", t, 1f) + (timeMs / 1000.0).toFloat() * SoftwareEffects.propFloat(fx, "SPEEED", t, 1f) * 0.3f
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val amp = intensity * min(w, h) * 0.012f
        for (y in 0 until h) {
            val ny = y.toFloat() / h
            for (x in 0 until w) {
                val nx = x.toFloat() / w
                val dx = sin(ny * freq * 2f + prog * 3f) * cos(nx * freq + prog) * amp
                val dy = cos(nx * freq * 2f + prog * 2.5f) * sin(ny * freq - prog) * amp
                val sx = (x + dx).roundToInt().coerceIn(0, w - 1)
                val sy = (y + dy).roundToInt().coerceIn(0, h - 1)
                out[y * w + x] = pix[sy * w + sx]
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyHardGlitch(src: Bitmap, fx: XmlNode, t: Float, timeMs: Double): Bitmap {
        val amount = SoftwareEffects.propFloat(fx, "amount", t, SoftwareEffects.propFloat(fx, "strength", t, 0.3f)).coerceIn(0f, 2f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val frameSeed = floor(timeMs / 90.0).toInt()
        val bandH = max(4, h / 18)
        for (y in 0 until h) {
            val band = y / bandH
            val hVal = sin((band * 17.3f + frameSeed * 31.7f)).let { it - floor(it) }
            val shift = if (hVal > 0.62f) ((hVal - 0.8f) * amount * w * 0.35f).roundToInt() else 0
            val row = y * w
            for (x in 0 until w) {
                val sx = (x + shift).coerceIn(0, w - 1)
                out[row + x] = pix[row + sx]
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyGlitchScatter(src: Bitmap, fx: XmlNode, t: Float, timeMs: Double): Bitmap {
        val strength = SoftwareEffects.propFloat(fx, "strength", t, 0.4f).coerceIn(0f, 2f)
        val out = applyHardGlitch(src, fx, t, timeMs)
        val rgbOff = (strength * 10f).roundToInt().coerceIn(2, 24)
        val w = out.width; val h = out.height
        val pix = IntArray(w * h); out.getPixels(pix, 0, w, 0, 0, w, h)
        val dst = IntArray(w * h)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val p = pix[row + x]
                val r = (pix[row + (x - rgbOff).coerceIn(0, w - 1)] ushr 16) and 0xFF
                val g = (p ushr 8) and 0xFF
                val b = pix[row + (x + rgbOff).coerceIn(0, w - 1)] and 0xFF
                dst[row + x] = (p and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
            }
        }
        out.recycle()
        return Bitmap.createBitmap(dst, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyVcr(src: Bitmap, fx: XmlNode, t: Float, timeMs: Double): Bitmap {
        val base = applyVhsTape(src, fx, t, timeMs)
        return applyHardGlitch(base, fx, t, timeMs).also { if (base !== src) base.recycle() }
    }

    private fun applyVhsNoise(src: Bitmap, fx: XmlNode, t: Float, timeMs: Double): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        val alpha = (SoftwareEffects.propFloat(fx, "alpha", t, 0.35f) * 180f).roundToInt().coerceIn(10, 220)
        val p = Paint().apply { strokeWidth = 2f }
        val seed = floor(timeMs / 45.0).toInt()
        for (i in 0 until 24) {
            val y = ((sin(i * 19.7f + seed * 7.3f) * 43758.5f).let { it - floor(it) }) * src.height
            val bright = if (i % 3 == 0) 255 else 0
            p.color = Color.argb(alpha, bright, bright, bright)
            c.drawLine(0f, y, src.width.toFloat(), y, p)
        }
        return out
    }

    private fun applyVhsTape(src: Bitmap, fx: XmlNode, t: Float, timeMs: Double): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val time = (timeMs / 1000.0).toFloat()
        val off = 4
        for (y in 0 until h) {
            val scan = if (y % 4 < 2) 0.86f else 1f
            val wave = (sin(y * 0.12f + time * 9f) * 2.5f).roundToInt()
            val row = y * w
            for (x in 0 until w) {
                val r = (((pix[row + (x + wave - off).coerceIn(0, w - 1)] ushr 16) and 0xFF) * scan).roundToInt()
                val p = pix[row + (x + wave).coerceIn(0, w - 1)]
                val g = (((p ushr 8) and 0xFF) * scan).roundToInt()
                val b = ((pix[row + (x + wave + off).coerceIn(0, w - 1)] and 0xFF) * scan).roundToInt()
                out[row + x] = (p and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyDither(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val bayer = intArrayOf(0,8,2,10, 12,4,14,6, 3,11,1,9, 15,7,13,5)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val p = pix[row + x]
                val a = p and 0xFF000000.toInt()
                val lum = (((p ushr 16) and 0xFF) * 0.299f + ((p ushr 8) and 0xFF) * 0.587f + (p and 0xFF) * 0.114f) / 255f
                val th = (bayer[(y and 3) * 4 + (x and 3)] + 0.5f) / 16f
                pix[row + x] = a or if (lum >= th) 0x00FFFFFF else 0x00000000
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyPixelExplosion(src: Bitmap, fx: XmlNode, t: Float, timeMs: Double): Bitmap {
        val pVal = SoftwareEffects.propFloat(fx, "progress", t, SoftwareEffects.propFloat(fx, "PROGRESS", t, 0.3f)).coerceIn(0f, 1.5f)
        if (pVal <= 0.01f) return src
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val cell = max(6, min(w, h) / 28)
        for (by in 0 until h step cell) {
            for (bx in 0 until w step cell) {
                val h1 = sin(bx * 0.13f + by * 0.27f)
                val h2 = cos(bx * 0.19f - by * 0.11f)
                val dx = (h1 * pVal * w * 0.35f).roundToInt()
                val dy = (h2 * pVal * h * 0.35f).roundToInt()
                for (yy in 0 until cell) {
                    val sy = by + yy; val dyPos = sy + dy
                    if (sy >= h || dyPos !in 0 until h) continue
                    for (xx in 0 until cell) {
                        val sx = bx + xx; val dxPos = sx + dx
                        if (sx >= w || dxPos !in 0 until w) continue
                        out[dyPos * w + dxPos] = pix[sy * w + sx]
                    }
                }
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyFake3d(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val depth = SoftwareEffects.propInt(fx, "depth", t, 12).coerceIn(2, 24)
        val angle = Math.toRadians(SoftwareEffects.propFloat(fx, "angle", t, 45f).toDouble())
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val dx = cos(angle).toFloat() * 1.4f; val dy = sin(angle).toFloat() * 1.4f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setScale(0.55f, 0.55f, 0.65f, 1f) })
        }
        for (i in depth downTo 1) c.drawBitmap(src, dx * i, dy * i, p)
        c.drawBitmap(src, 0f, 0f, null)
        return out
    }

    private fun applyShadedLight(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        val color = SoftwareEffects.propColor(fx, "color", t, 0xFFFFEECC.toInt())
        val r = max(src.width, src.height) * 0.75f
        val p = Paint().apply {
            shader = RadialGradient(
                src.width * 0.35f, src.height * 0.3f, r,
                intArrayOf(Color.argb(145, Color.red(color), Color.green(color), Color.blue(color)), Color.argb(130, 0, 0, 0)),
                floatArrayOf(0f, 1f), Shader.TileMode.CLAMP,
            )
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
        c.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), p)
        return out
    }

    private fun applyRepeat(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val count = SoftwareEffects.propInt(fx, "count", t, 3).coerceIn(1, 8)
        val (ox, oy) = SoftwareEffects.propVec2(fx, "offset", t, 40f, 0f)
        val scale = SoftwareEffects.propFloat(fx, "scale", t, 1f).coerceIn(0.3f, 2f)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val m = Matrix()
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        for (i in count - 1 downTo 0) {
            val s = scale.pow(i)
            m.reset()
            m.setScale(s, s, src.width * 0.5f, src.height * 0.5f)
            m.postTranslate(ox * i, oy * i)
            p.alpha = ((1f - i.toFloat() / (count + 1)) * 255f).roundToInt().coerceIn(40, 255)
            c.drawBitmap(src, m, p)
        }
        return out
    }
}
