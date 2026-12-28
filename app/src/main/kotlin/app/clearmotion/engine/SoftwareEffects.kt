package app.clearmotion.engine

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
import app.clearmotion.compat.ForeignEffectIds
import app.clearmotion.model.Layer
import app.clearmotion.model.XmlNode
import app.clearmotion.model.effectProperty
import app.clearmotion.model.parseColor
import app.clearmotion.model.valueAt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal object SoftwareEffects {
    private val CURSORS = arrayOf("", "_", "█", "▌", "▁", "▏", "▕", "▯", "▎")

    fun canonicalId(raw: String): String =
        ForeignEffectIds.ids[raw] ?: raw

    fun propFloat(effect: XmlNode, name: String, t: Float, default: Float): Float =
        effect.effectProperty(name)?.valueAt(t)?.split(',')?.firstOrNull()?.trim()?.toFloatOrNull() ?: default

    fun propVec2(effect: XmlNode, name: String, t: Float, dx: Float, dy: Float): Pair<Float, Float> {
        val parts = effect.effectProperty(name)?.valueAt(t)?.split(',')?.mapNotNull { it.trim().toFloatOrNull() }
        return (parts?.getOrNull(0) ?: dx) to (parts?.getOrNull(1) ?: dy)
    }

    fun propBool(effect: XmlNode, name: String, t: Float, default: Boolean): Boolean =
        effect.effectProperty(name)?.valueAt(t)?.let { it == "true" || it == "1" } ?: default

    fun propColor(effect: XmlNode, name: String, t: Float, default: Int): Int =
        effect.effectProperty(name)?.valueAt(t)?.let(::parseColor) ?: default

    fun propInt(effect: XmlNode, name: String, t: Float, default: Int): Int =
        propFloat(effect, name, t, default.toFloat()).roundToInt()

    private fun triangleWave(x: Float): Float {
        val f = x - kotlin.math.floor(x)
        return if (f < 0.25f) f * 4f else if (f < 0.75f) 2f - f * 4f else f * 4f - 4f
    }

    data class TransformDelta(val dx: Float = 0f, val dy: Float = 0f, val dz: Float = 0f, val dAngle: Float = 0f)

    fun computeTransformDelta(effects: List<XmlNode>, t: Float, timeMs: Double): TransformDelta {
        var dx = 0f
        var dy = 0f
        var dz = 0f
        var dAngle = 0f
        val timeSec = (timeMs / 1000.0).toFloat()
        for (fx in effects) {
            if (fx["hidden"] == "true") continue
            when (canonicalId(fx["id"] ?: "")) {
                "absent.swing2" -> {
                    val freq = propFloat(fx, "freq", t, 2f)
                    val a1 = propFloat(fx, "a1", t, -30f)
                    val a2 = propFloat(fx, "a2", t, 30f)
                    val phase = propFloat(fx, "phase", t, 0f)
                    val waveType = propInt(fx, "type", t, 0)
                    val cyc = timeSec * freq + phase
                    val m = if (waveType == 0) sin(cyc * 2f * PI.toFloat()) else triangleWave(cyc)
                    dAngle += ((a2 - a1) * ((m + 1f) * 0.5f)) + a1
                }
                "absent.oscillate3" -> {
                    val dir = propInt(fx, "direction", t, 0)
                    val angleDeg = propFloat(fx, "angle", t, 45f)
                    val freq = propFloat(fx, "freq", t, 2f)
                    val mag = propFloat(fx, "mag", t, 25f)
                    val waveType = propInt(fx, "type", t, 0)
                    val phase = propFloat(fx, "phase", t, 0f)
                    val rad = Math.toRadians((90f - angleDeg).toDouble())
                    val ux = sin(rad).toFloat()
                    val uy = cos(rad).toFloat()
                    val cyc = timeSec * freq + phase
                    val m = if (waveType == 0) sin(cyc * 2f * PI.toFloat()) else triangleWave(cyc)
                    when (dir) {
                        1 -> dz += mag * m
                        2 -> {
                            dx += ux * mag * m
                            dy += uy * mag * m
                            val cyc2 = timeSec * freq + phase + if (waveType == 0) 0.25f else 0.125f
                            val m2 = if (waveType == 0) sin(cyc2 * 2f * PI.toFloat()) else triangleWave(cyc2)
                            dz += mag * m2
                        }
                        else -> {
                            dx += ux * mag * m
                            dy += uy * mag * m
                        }
                    }
                }
                "absent.vshake" -> {
                    val xmag = propFloat(fx, "xmag", t, propFloat(fx, "mag", t, 15f))
                    val ymag = propFloat(fx, "ymag", t, propFloat(fx, "mag", t, 40f))
                    val zmag = propFloat(fx, "zmag", t, 1f)
                    val tmag = propFloat(fx, "tmag", t, propFloat(fx, "rot", t, 10f))
                    val freq = propFloat(fx, "freq", t, 2f).coerceAtLeast(0.05f)
                    val xfreq = propFloat(fx, "xfreq", t, freq)
                    val yfreq = propFloat(fx, "yfreq", t, freq)
                    val zfreq = propFloat(fx, "zfreq", t, freq)
                    val tfreq = propFloat(fx, "tfreq", t, freq)
                    dx += (sin(timeSec * xfreq * 2f) * 0.7f + cos(timeSec * xfreq * 4.7f) * 0.3f) * xmag
                    dy += (cos(timeSec * yfreq * 2f) * 0.7f + sin(timeSec * yfreq * 5.3f) * 0.3f) * ymag
                    dz += sin(timeSec * zfreq * 2.3f) * zmag * 12f
                    dAngle += sin(timeSec * tfreq * 1.9f) * (tmag * 0.25f)
                }
                "absent.vshakenew" -> {
                    val amp = propFloat(fx, "amp", t, 1f)
                    val freq = propFloat(fx, "freq", t, 8f)
                    val xa = propFloat(fx, "xrandamp", t, 192f) * 0.15f + propFloat(fx, "xwaveamp", t, 0f) * 0.25f
                    val ya = propFloat(fx, "yrandamp", t, 96f) * 0.15f + propFloat(fx, "ywaveamp", t, 0f) * 0.25f
                    val ta = propFloat(fx, "trandamp", t, 0f) + propFloat(fx, "twaveamp", t, 0f)
                    val za = propFloat(fx, "zrandamp", t, 0f) + propFloat(fx, "zwaveamp", t, 0f)
                    val xf = propFloat(fx, "xrandfreq", t, 1f) * freq
                    val yf = propFloat(fx, "yrandfreq", t, 1f) * freq
                    dx += (sin(timeSec * xf * 1.7f) * 0.65f + cos(timeSec * xf * 3.9f) * 0.35f) * xa * amp
                    dy += (cos(timeSec * yf * 2.1f) * 0.65f + sin(timeSec * yf * 4.3f) * 0.35f) * ya * amp
                    dz += sin(timeSec * freq * 1.3f) * za * amp
                    dAngle += sin(timeSec * freq * 1.1f) * ta * amp * 0.2f
                }
                "absent.objectevo" -> {
                    val px = propFloat(fx, "posx", t, 0f)
                    val py = propFloat(fx, "posy", t, 0f)
                    val pz = propFloat(fx, "posz", t, 1f)
                    val ang = propFloat(fx, "angle", t, 0f)
                    val speed = propFloat(fx, "speed", t, 1f)
                    val amp = propFloat(fx, "amplitude", t, propFloat(fx, "amount", t, 0f))
                    dx += px * 200f + sin(timeSec * speed * 1.8f) * amp
                    dy += -py * 200f + cos(timeSec * speed * 1.3f) * amp
                    dz += (pz - 1f) * 400f
                    dAngle += ang
                }
            }
        }
        return TransformDelta(dx, dy, dz, dAngle)
    }

    fun applyTextProgress(text: String, effects: List<XmlNode>, t: Float, timeMs: Double, durationMs: Float): String {
        var out = text
        for (fx in effects) {
            if (fx["hidden"] == "true") continue
            if (canonicalId(fx["id"] ?: "") == "absent.textprogress") {
                val start = propFloat(fx, "start", t, 0f).coerceIn(0f, 1f)
                val end = propFloat(fx, "end", t, 1f).coerceIn(0f, 1f)
                val cursorIdx = propInt(fx, "cursor", t, 0).coerceIn(0, CURSORS.lastIndex)
                val blink = propBool(fx, "blink", t, false)
                val sIdx = (out.length * start).roundToInt().coerceIn(0, out.length)
                val eIdx = (out.length * end).roundToInt().coerceIn(sIdx, out.length)
                var cursor = CURSORS[cursorIdx]
                if (blink && cursor.isNotEmpty()) {
                    val cycles = (timeMs / 1000.0) * 2.0
                    if (cycles % 2.0 > 1.0) cursor = ""
                }
                out = out.substring(sIdx, eIdx) + cursor
            }
        }
        return out
    }

    data class TextTransformParams(
        val start: Float, val end: Float, val phase: Float,
        val component: Int, val anchor: Int,
        val offsetX: Float, val offsetY: Float,
        val angle: Float, val scale: Float, val stretch: Float, val alpha: Float,
        val useFillColor: Boolean, val fillColor: Int,
        val easeIn: Float, val easeOut: Float, val overlap: Float, val shape: Int,
        val randomOrder: Boolean, val seed: Float,
    )

    fun activeTextTransform(effects: List<XmlNode>, t: Float): TextTransformParams? {
        val fx = effects.lastOrNull { it["hidden"] != "true" && canonicalId(it["id"] ?: "") == "absent.texttransform" } ?: return null
        val (ox, oy) = propVec2(fx, "offset", t, 0f, 0f)
        return TextTransformParams(
            start = propFloat(fx, "start", t, 0f),
            end = propFloat(fx, "end", t, 1f),
            phase = propFloat(fx, "phase", t, 0f),
            component = propInt(fx, "component", t, 1),
            anchor = propInt(fx, "anchor", t, 0),
            offsetX = ox, offsetY = oy,
            angle = propFloat(fx, "angle", t, 0f),
            scale = propFloat(fx, "scale", t, 0f),
            stretch = propFloat(fx, "stretch", t, 0f),
            alpha = propFloat(fx, "alpha", t, 0f),
            useFillColor = propBool(fx, "useFillColor", t, false),
            fillColor = propColor(fx, "fillColor", t, 0xFF00FF00.toInt()),
            easeIn = propFloat(fx, "easeIn", t, 0f),
            easeOut = propFloat(fx, "easeOut", t, 0f),
            overlap = propFloat(fx, "overlap", t, 0f),
            shape = propInt(fx, "shape", t, 0),
            randomOrder = propBool(fx, "randomOrder", t, false),
            seed = propFloat(fx, "seed", t, 0f),
        )
    }

    fun textTransformWeight(index: Int, count: Int, p: TextTransformParams): Float {
        if (count <= 0) return 0f
        val pos = if (p.randomOrder) {
            val h = sin((index + 1) * 12.9898f + p.seed * 78.233f) * 43758.5453f
            h - kotlin.math.floor(h)
        } else if (count == 1) 0f else index.toFloat() / (count - 1).coerceAtLeast(1)

        val lo = p.start + p.phase
        val hi = p.end + p.phase
        val span = (hi - lo).coerceAtLeast(0.001f)
        val halfOverlap = p.overlap.coerceAtLeast(0f) * 0.5f / count.coerceAtLeast(1)
        val dStart = pos - lo
        val dEnd = hi - pos
        val inside = when (p.shape) {
            1 -> { // smooth
                val norm = ((pos - lo) / span).coerceIn(0f, 1f)
                if (pos < lo - halfOverlap || pos > hi + halfOverlap) 0f
                else sin(norm * PI.toFloat()).coerceIn(0f, 1f)
            }
            2 -> { // triangle
                val norm = ((pos - lo) / span).coerceIn(0f, 1f)
                if (pos < lo || pos > hi) 0f
                else 1f - abs(norm * 2f - 1f)
            }
            else -> { // square with optional ease/overlap feather
                val feather = max(0.001f, halfOverlap + max(abs(p.easeIn), abs(p.easeOut)) * 0.1f)
                when {
                    dStart < 0f || dEnd < 0f -> 0f
                    dStart < feather -> (dStart / feather).coerceIn(0f, 1f)
                    dEnd < feather -> (dEnd / feather).coerceIn(0f, 1f)
                    else -> 1f
                }
            }
        }
        return inside.coerceIn(0f, 1f)
    }

    fun applyRasterEffects(
        src: Bitmap,
        effects: List<XmlNode>,
        layer: Layer,
        timeMs: Double,
        velocityX: Float = 0f,
        velocityY: Float = 0f,
        angularVelocity: Float = 0f,
        scaleVelocity: Float = 0f,
    ): Bitmap {
        var current = src
        val t = layer.t
        for (fx in effects) {
            if (fx["hidden"] == "true") continue
            val id = canonicalId(fx["id"] ?: "")
            val next = when (id) {
                "absent.blur" -> applyBoxBlur(current, (propFloat(fx, "strength", t, 10f) * 0.35f).roundToInt().coerceIn(0, 24))
                "absent.gaussianblur" -> {
                    val s = propFloat(fx, "strength", t, 0.15f)
                    val radius = (s * min(current.width, current.height) * 0.08f).roundToInt().coerceIn(0, 28)
                    applyBoxBlur(current, radius, passes = 3)
                }
                "absent.directionalblur" -> {
                    val s = propFloat(fx, "blurLength", t, propFloat(fx, "strength", t, 20f))
                    val angle = propFloat(fx, "angle", t, 0f)
                    applyDirectionalBlur(current, s, angle)
                }
                "absent.motionblur" -> {
                    val s = propFloat(fx, "length", t, propFloat(fx, "strength", t, 40f))
                    val angle = propFloat(fx, "angle", t, 0f)
                    applyDirectionalBlur(current, s, angle)
                }
                "absent.motionblur4" -> {
                    val tune = propFloat(fx, "tune", t, 1f)
                    val usePos = propBool(fx, "usePos", t, true)
                    val useAngle = propBool(fx, "useAngle", t, true)
                    var out = current
                    if (usePos) {
                        val mag = hypot(velocityX, velocityY) * tune * 0.25f
                        if (mag > 0.5f) {
                            val angle = Math.toDegrees(kotlin.math.atan2(velocityY.toDouble(), velocityX.toDouble())).toFloat()
                            out = applyDirectionalBlur(out, mag.coerceAtMost(40f), angle)
                        }
                    }
                    if (useAngle && abs(angularVelocity * tune) > 0.5f) {
                        out = applySpinBlur(out, 0f, 0f, abs(angularVelocity * tune).coerceAtMost(45f))
                    }
                    out
                }
                "absent.spinblur2" -> {
                    val (cx, cy) = propVec2(fx, "centerPoint", t, 0f, 0f)
                    val angle = propFloat(fx, "angle", t, 5f)
                    applySpinBlur(current, cx, cy, angle)
                }
                "absent.radialblur" -> {
                    val (cxN, cyN) = propVec2(fx, "center", t, 0.5f, 0.5f)
                    val s = propFloat(fx, "strength", t, 0.5f)
                    applySpinBlurNorm(current, cxN, cyN, s * 32f)
                }
                "absent.pixelate" -> applyPixelateSimple(current, propFloat(fx, "blockSize", t, 10f))
                "absent.pixelate2" -> applyPixelate2(current, fx, t)
                "absent.pinchbulge2" -> applyPinchBulge2(current, fx, t)
                "absent.bulge" -> applyBulgeSimple(current, fx, t)
                "absent.stretchsegment" -> applyStretchSegment(current, fx, t)
                "absent.halftonedots" -> applyHalftoneDots(current, fx, t)
                "absent.halftone" -> applyHalftoneSimple(current, fx, t)
                "absent.invert" -> applyInvert(current, propFloat(fx, "amount", t, 1f), propFloat(fx, "invert_alpha", t, 0f) > 0.5f)
                "absent.sepia" -> {
                    val k = propFloat(fx, "amount", t, 1f).coerceIn(0f, 1f)
                    val cm = ColorMatrix().apply {
                        val sepia = ColorMatrix(floatArrayOf(
                            0.393f, 0.769f, 0.189f, 0f, 0f,
                            0.349f, 0.686f, 0.168f, 0f, 0f,
                            0.272f, 0.534f, 0.131f, 0f, 0f,
                            0f, 0f, 0f, 1f, 0f,
                        ))
                        val arr = FloatArray(20)
                        val idM = ColorMatrix().array
                        for (i in 0..19) arr[i] = idM[i] * (1f - k) + sepia.array[i] * k
                        set(arr)
                    }
                    applyColorMatrix(current, cm)
                }
                "absent.brightnesscontrast" -> {
                    val b = propFloat(fx, "brightness", t, 0f) * 255f
                    val c = 1f + propFloat(fx, "contrast", t, 0f)
                    val off = 128f * (1f - c) + b
                    applyColorMatrix(current, ColorMatrix(floatArrayOf(
                        c, 0f, 0f, 0f, off,
                        0f, c, 0f, 0f, off,
                        0f, 0f, c, 0f, off,
                        0f, 0f, 0f, 1f, 0f,
                    )))
                }
                "absent.exposure" -> {
                    val ev = propFloat(fx, "stops", t, propFloat(fx, "exposure", t, 0.7f))
                    val offset = propFloat(fx, "offset", t, 0f) * 255f
                    val gamma = propFloat(fx, "gamma", t, 1f).coerceIn(0.1f, 4f)
                    val gain = 2f.pow(ev)
                    applyExposure(current, gain, offset, gamma)
                }
                "absent.huesaturation" -> {
                    val sat = propFloat(fx, "saturation", t, 1.4f).coerceIn(0f, 4f)
                    val hue = propFloat(fx, "hue", t, 60f)
                    val light = propFloat(fx, "lightness", t, 0f) * 255f
                    val cm = ColorMatrix().apply { setSaturation(sat) }
                    if (abs(hue) > 0.1f) cm.postConcat(hueRotateMatrix(hue))
                    if (abs(light) > 0.5f) {
                        cm.postConcat(ColorMatrix(floatArrayOf(
                            1f, 0f, 0f, 0f, light,
                            0f, 1f, 0f, 0f, light,
                            0f, 0f, 1f, 0f, light,
                            0f, 0f, 0f, 1f, 0f,
                        )))
                    }
                    applyColorMatrix(current, cm)
                }
                "absent.tint" -> applyTintDual(current, fx, t)
                "absent.solid" -> {
                    val color = propColor(fx, "color", t, 0xFF3D7BF5.toInt())
                    val amount = propFloat(fx, "amount", t, 0.5f).coerceIn(0f, 1f)
                    applySolid(current, color, amount)
                }
                "absent.glow" -> {
                    val rawRadius = propFloat(fx, "radius", t, 100f)
                    val radius = (rawRadius * 0.16f).roundToInt().coerceIn(1, 22)
                    val alpha = propFloat(fx, "alpha", t, propFloat(fx, "intensity", t, 0.75f)).coerceIn(0f, 3f)
                    val glowColor = propColor(fx, "color", t, 0xFFFFFFAA.toInt())
                    applyGlow(current, radius, alpha, glowColor)
                }
                "absent.vignette" -> {
                    val amount = propFloat(fx, "amount", t, 0.5f).coerceIn(0f, 1f)
                    val radius = propFloat(fx, "radius", t, 1.0f).coerceIn(0f, 1.5f)
                    val softness = propFloat(fx, "softness", t, 0.5f).coerceIn(0.01f, 1f)
                    val roundness = propFloat(fx, "roundness", t, 1.0f).coerceIn(0f, 1f)
                    applyVignette(current, amount, radius, softness, roundness)
                }
                "absent.rgbsplit" -> {
                    val dist = propFloat(fx, "splitDistance", t, propFloat(fx, "amount", t, propFloat(fx, "offset", t, 12f)))
                    val angle = propFloat(fx, "angle", t, 0f)
                    applyRgbSplit(current, dist, angle)
                }
                "absent.scanlines" -> {
                    val spacing = propFloat(fx, "spacing", t, 6f)
                    val darkness = propFloat(fx, "darkness", t, propFloat(fx, "intensity", t, 0.4f))
                    val roll = propFloat(fx, "roll_speed", t, 0f)
                    applyScanlines(current, spacing, darkness, (timeMs / 1000.0).toFloat() * roll)
                }
                "absent.mirror" -> {
                    val angle = propFloat(fx, "angle", t, 90f)
                    val (cx, cy) = propVec2(fx, "center", t, 0.5f, 0.5f)
                    applyMirror(current, angle, cx, cy)
                }
                "absent.threshold" -> applyThreshold(current, propFloat(fx, "level", t, propFloat(fx, "threshold", t, 0.5f)), propFloat(fx, "softness", t, 0.02f))
                "absent.posterize" -> applyPosterize(current, propFloat(fx, "levels", t, 4f).roundToInt().coerceIn(2, 32))
                "absent.chromakey" -> applyChromaKey(
                    current,
                    propColor(fx, "key", t, propColor(fx, "color", t, 0xFF00FF00.toInt())),
                    propFloat(fx, "tolerance", t, 0.25f),
                    propFloat(fx, "softness", t, 0.1f),
                )
                "absent.lumakey" -> applyLumaKey(
                    current,
                    propFloat(fx, "threshold", t, 0.3f),
                    propFloat(fx, "softness", t, 0.1f),
                    propBool(fx, "invert", t, false),
                )
                else -> ExtraRasterEffects.apply(id, current, fx, t, timeMs)
                    ?: ExtendedEffects.apply(id, current, fx, t, timeMs)
                    ?: ProceduralEffects.apply(id, current, fx, t, timeMs)
                    ?: TryaEffects.apply(id, current, fx, t, timeMs)
                    ?: current
            }
            if (next !== current && current !== src) current.recycle()
            current = next
        }
        return current
    }

    private fun ensureSoftware(src: Bitmap): Bitmap =
        if (src.config == Bitmap.Config.ARGB_8888 && src.isMutable) src
        else src.copy(Bitmap.Config.ARGB_8888, true)

    private fun applyColorMatrix(src: Bitmap, cm: ColorMatrix): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(cm) }
        c.drawBitmap(src, 0f, 0f, p)
        return out
    }

    private fun hueRotateMatrix(degrees: Float): ColorMatrix {
        val r = Math.toRadians(degrees.toDouble())
        val cosV = cos(r).toFloat()
        val sinV = sin(r).toFloat()
        val lumR = 0.213f; val lumG = 0.715f; val lumB = 0.072f
        return ColorMatrix(floatArrayOf(
            lumR + cosV * (1 - lumR) + sinV * (-lumR), lumG + cosV * (-lumG) + sinV * (-lumG), lumB + cosV * (-lumB) + sinV * (1 - lumB), 0f, 0f,
            lumR + cosV * (-lumR) + sinV * 0.143f, lumG + cosV * (1 - lumG) + sinV * 0.140f, lumB + cosV * (-lumB) + sinV * (-0.283f), 0f, 0f,
            lumR + cosV * (-lumR) + sinV * (-(1 - lumR)), lumG + cosV * (-lumG) + sinV * lumG, lumB + cosV * (1 - lumB) + sinV * lumB, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ))
    }

    internal fun boxBlurPublic(src: Bitmap, radius: Int, passes: Int = 2): Bitmap = applyBoxBlur(src, radius, passes)

    private fun applyBoxBlur(src: Bitmap, radius: Int, passes: Int = 2): Bitmap {
        if (radius <= 0 || src.width < 2 || src.height < 2) return src
        val w = src.width
        val h = src.height
        val n = w * h
        val pix = IntArray(n)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        // Work in premultiplied RGB so transparent borders never bleed dark halos into opaque edges.
        val pa = IntArray(n)
        val pr = IntArray(n)
        val pg = IntArray(n)
        val pb = IntArray(n)
        for (i in 0 until n) {
            val p = pix[i]
            val a = (p ushr 24) and 0xFF
            pa[i] = a
            pr[i] = (((p ushr 16) and 0xFF) * a + 127) / 255
            pg[i] = (((p ushr 8) and 0xFF) * a + 127) / 255
            pb[i] = ((p and 0xFF) * a + 127) / 255
        }
        val ta = IntArray(n)
        val tr = IntArray(n)
        val tg = IntArray(n)
        val tb = IntArray(n)
        val div = radius * 2 + 1
        repeat(passes) {
            for (y in 0 until h) {
                var a = 0; var r = 0; var g = 0; var b = 0
                val row = y * w
                for (i in -radius..radius) {
                    val idx = row + i.coerceIn(0, w - 1)
                    a += pa[idx]; r += pr[idx]; g += pg[idx]; b += pb[idx]
                }
                for (x in 0 until w) {
                    val dst = row + x
                    ta[dst] = a / div
                    tr[dst] = r / div
                    tg[dst] = g / div
                    tb[dst] = b / div
                    val outIdx = row + (x - radius).coerceIn(0, w - 1)
                    val inIdx = row + (x + radius + 1).coerceIn(0, w - 1)
                    a += pa[inIdx] - pa[outIdx]
                    r += pr[inIdx] - pr[outIdx]
                    g += pg[inIdx] - pg[outIdx]
                    b += pb[inIdx] - pb[outIdx]
                }
            }
            for (x in 0 until w) {
                var a = 0; var r = 0; var g = 0; var b = 0
                for (i in -radius..radius) {
                    val idx = i.coerceIn(0, h - 1) * w + x
                    a += ta[idx]; r += tr[idx]; g += tg[idx]; b += tb[idx]
                }
                for (y in 0 until h) {
                    val dst = y * w + x
                    pa[dst] = a / div
                    pr[dst] = r / div
                    pg[dst] = g / div
                    pb[dst] = b / div
                    val outIdx = (y - radius).coerceIn(0, h - 1) * w + x
                    val inIdx = (y + radius + 1).coerceIn(0, h - 1) * w + x
                    a += ta[inIdx] - ta[outIdx]
                    r += tr[inIdx] - tr[outIdx]
                    g += tg[inIdx] - tg[outIdx]
                    b += tb[inIdx] - tb[outIdx]
                }
            }
        }
        for (i in 0 until n) {
            val a = pa[i].coerceIn(0, 255)
            if (a == 0) {
                pix[i] = 0
            } else {
                val r = ((pr[i] * 255 + (a / 2)) / a).coerceIn(0, 255)
                val g = ((pg[i] * 255 + (a / 2)) / a).coerceIn(0, 255)
                val b = ((pb[i] * 255 + (a / 2)) / a).coerceIn(0, 255)
                pix[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    internal fun premulPixels(src: Bitmap): IntArray {
        val w = src.width
        val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        return pix
    }

    internal fun samplePremulBilinear(
        pix: IntArray, w: Int, h: Int, fx: Float, fy: Float, out: FloatArray,
    ) {
        if (fx < -0.5f || fy < -0.5f || fx > w - 0.5f || fy > h - 0.5f) {
            out[0] = 0f; out[1] = 0f; out[2] = 0f; out[3] = 0f
            return
        }
        val x0 = kotlin.math.floor(fx).toInt()
        val y0 = kotlin.math.floor(fy).toInt()
        val tx = fx - x0
        val ty = fy - y0
        val itx = 1f - tx
        val ity = 1f - ty
        val w00 = itx * ity
        val w10 = tx * ity
        val w01 = itx * ty
        val w11 = tx * ty
        fun getP(x: Int, y: Int): Int {
            if (x < 0 || y < 0 || x >= w || y >= h) return 0
            return pix[y * w + x]
        }
        val p00 = getP(x0, y0)
        val p10 = getP(x0 + 1, y0)
        val p01 = getP(x0, y0 + 1)
        val p11 = getP(x0 + 1, y0 + 1)
        val a00 = ((p00 ushr 24) and 0xFF).toFloat()
        val a10 = ((p10 ushr 24) and 0xFF).toFloat()
        val a01 = ((p01 ushr 24) and 0xFF).toFloat()
        val a11 = ((p11 ushr 24) and 0xFF).toFloat()
        val a = a00 * w00 + a10 * w10 + a01 * w01 + a11 * w11
        val inv = 1f / 255f
        val r = ((p00 ushr 16) and 0xFF) * a00 * w00 + ((p10 ushr 16) and 0xFF) * a10 * w10 +
            ((p01 ushr 16) and 0xFF) * a01 * w01 + ((p11 ushr 16) and 0xFF) * a11 * w11
        val g = ((p00 ushr 8) and 0xFF) * a00 * w00 + ((p10 ushr 8) and 0xFF) * a10 * w10 +
            ((p01 ushr 8) and 0xFF) * a01 * w01 + ((p11 ushr 8) and 0xFF) * a11 * w11
        val b = (p00 and 0xFF) * a00 * w00 + (p10 and 0xFF) * a10 * w10 +
            (p01 and 0xFF) * a01 * w01 + (p11 and 0xFF) * a11 * w11
        out[0] = r * inv
        out[1] = g * inv
        out[2] = b * inv
        out[3] = a
    }

    internal fun packPremul(rSum: Float, gSum: Float, bSum: Float, aSum: Float, invSamples: Float): Int {
        val a = (aSum * invSamples).roundToInt().coerceIn(0, 255)
        if (a == 0) return 0
        val scale = 255f / aSum
        val r = (rSum * scale).roundToInt().coerceIn(0, 255)
        val g = (gSum * scale).roundToInt().coerceIn(0, 255)
        val b = (bSum * scale).roundToInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }

    internal fun directionalBlurExact(src: Bitmap, strength: Float, angleDeg: Float, samples: Int = 11): Bitmap {
        if (strength < 0.5f) return src
        val w = src.width
        val h = src.height
        val pix = premulPixels(src)
        val out = IntArray(w * h)
        val rad = Math.toRadians(angleDeg.toDouble())
        val dx = cos(rad).toFloat() * strength
        val dy = sin(rad).toFloat() * strength
        val inv = 1f / samples
        val s = FloatArray(4)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var r = 0f; var g = 0f; var b = 0f; var a = 0f
                for (i in 0 until samples) {
                    val f = (i.toFloat() / (samples - 1)) - 0.5f
                    samplePremulBilinear(pix, w, h, x + dx * f, y + dy * f, s)
                    r += s[0]; g += s[1]; b += s[2]; a += s[3]
                }
                out[y * w + x] = packPremul(r, g, b, a, inv)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyDirectionalBlur(src: Bitmap, strength: Float, angleDeg: Float): Bitmap =
        directionalBlurExact(src, strength, angleDeg, samples = 11)

    private fun applySpinBlur(src: Bitmap, cxOff: Float, cyOff: Float, angleDeg: Float): Bitmap {
        val cx = src.width * 0.5f + cxOff * (src.width / 500f)
        val cy = src.height * 0.5f - cyOff * (src.height / 500f)
        return applySpinBlurPx(src, cx, cy, angleDeg)
    }

    private fun applySpinBlurNorm(src: Bitmap, cxN: Float, cyN: Float, angleDeg: Float): Bitmap =
        applySpinBlurPx(src, cxN * src.width, cyN * src.height, angleDeg)

    internal fun applySpinBlurPx(src: Bitmap, cx: Float, cy: Float, angleDeg: Float): Bitmap {
        if (angleDeg < 0.5f) return src
        val w = src.width
        val h = src.height
        val pix = premulPixels(src)
        val out = IntArray(w * h)
        val samples = (angleDeg * 0.5f).roundToInt().coerceIn(5, 17)
        val cosA = FloatArray(samples)
        val sinA = FloatArray(samples)
        for (i in 0 until samples) {
            val f = (i.toFloat() / (samples - 1)) - 0.5f
            val rad = Math.toRadians((angleDeg * f).toDouble())
            cosA[i] = cos(rad).toFloat()
            sinA[i] = sin(rad).toFloat()
        }
        val inv = 1f / samples
        val s = FloatArray(4)
        for (y in 0 until h) {
            val ry = y - cy
            for (x in 0 until w) {
                val rx = x - cx
                var r = 0f; var g = 0f; var b = 0f; var a = 0f
                for (i in 0 until samples) {
                    val sx = cx + rx * cosA[i] - ry * sinA[i]
                    val sy = cy + rx * sinA[i] + ry * cosA[i]
                    samplePremulBilinear(pix, w, h, sx, sy, s)
                    r += s[0]; g += s[1]; b += s[2]; a += s[3]
                }
                out[y * w + x] = packPremul(r, g, b, a, inv)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyPixelateSimple(src: Bitmap, blockSize: Float): Bitmap {
        val b = blockSize.roundToInt().coerceAtLeast(2)
        val sw = (src.width / b).coerceAtLeast(1)
        val sh = (src.height / b).coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(src, sw, sh, false)
        val out = Bitmap.createScaledBitmap(small, src.width, src.height, false)
        small.recycle()
        return out
    }

    private fun applyPixelate2(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val size = propFloat(fx, "size", t, 20f).coerceAtLeast(1f)
        val (sx, sy) = propVec2(fx, "stretch", t, 1f, 1f)
        val (ox, oy) = propVec2(fx, "offset", t, 0f, 0f)
        val angle = Math.toRadians(propFloat(fx, "angle", t, 0f).toDouble())
        val vignette = propFloat(fx, "vignette", t, 0f).coerceIn(0f, 1f)
        val threshold = propFloat(fx, "threshold", t, 0f).coerceIn(0f, 1f)
        val saturation = propFloat(fx, "saturation", t, 0f).coerceIn(0f, 1f)

        val w = src.width
        val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)

        val cs = cos(angle).toFloat()
        val sn = sin(angle).toFloat()
        val pw = (size * sx.coerceAtLeast(0.05f)).coerceAtLeast(1f)
        val ph = (size * sy.coerceAtLeast(0.05f)).coerceAtLeast(1f)
        val cx = w * 0.5f
        val cy = h * 0.5f
        val shiftX = ox * 0.001f * w
        val shiftY = oy * 0.001f * h

        for (y in 0 until h) {
            val ry = y - cy
            for (x in 0 until w) {
                val rx = x - cx
                val ux = rx * cs - ry * sn - shiftX
                val uy = rx * sn + ry * cs - shiftY
                val bx = kotlin.math.floor(ux / pw)
                val by = kotlin.math.floor(uy / ph)
                val fxIn = (ux / pw - bx) - 0.5f
                val fyIn = (uy / ph - by) - 0.5f
                val scx = (bx + 0.5f) * pw + shiftX
                val scy = (by + 0.5f) * ph + shiftY
                val sampleX = (scx * cs + scy * sn + cx).roundToInt().coerceIn(0, w - 1)
                val sampleY = (-scx * sn + scy * cs + cy).roundToInt().coerceIn(0, h - 1)
                val c = pix[sampleY * w + sampleX]
                var a = ((c ushr 24) and 0xFF) / 255f
                var r = ((c ushr 16) and 0xFF) / 255f
                var g = ((c ushr 8) and 0xFF) / 255f
                var b = (c and 0xFF) / 255f
                if (a < threshold) {
                    out[y * w + x] = 0
                    continue
                }
                if (a > 0f && saturation > 0f) {
                    val div = a / max(a, saturation)
                    r = (r / div).coerceIn(0f, 1f)
                    g = (g / div).coerceIn(0f, 1f)
                    b = (b / div).coerceIn(0f, 1f)
                }
                if (size >= 1.5f && vignette > 0f) {
                    val d = hypot(fxIn, fyIn).coerceIn(0f, 1f)
                    val m = vignette * d
                    r = r * (1f - m) + min(r * r * r, 0.9f) * m
                    g = g * (1f - m) + min(g * g * g, 0.9f) * m
                    b = b * (1f - m) + min(b * b * b, 0.9f) * m
                    a = a * (1f - m) + (a * a * a) * m
                }
                out[y * w + x] = ((a * 255f).roundToInt().coerceIn(0, 255) shl 24) or
                    ((r * 255f).roundToInt().coerceIn(0, 255) shl 16) or
                    ((g * 255f).roundToInt().coerceIn(0, 255) shl 8) or
                    (b * 255f).roundToInt().coerceIn(0, 255)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyStretchSegment(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val angle = Math.toRadians(propFloat(fx, "angle", t, 0f).toDouble())
        val stretch = propFloat(fx, "stretch", t, 10f) / 500f
        val offset = propFloat(fx, "offset", t, 0f) / 1000f
        val smooth = propFloat(fx, "smooth", t, 0f).coerceIn(0f, 1f)
        val vx = cos(angle).toFloat()
        val vy = sin(angle).toFloat()

        val w = src.width
        val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val k = max(0.00001f, smooth * abs(stretch))
        for (y in 0 until h) {
            val sy = y.toFloat() / h - 0.5f
            for (x in 0 until w) {
                val sx = x.toFloat() / w - 0.5f
                val dist = sx * vx + sy * vy + offset
                val ad = abs(dist)
                val hk = max(k - abs(stretch - ad), 0f) / k
                val d = min(stretch, ad) - hk * hk * hk * k / 6f
                val sign = if (dist >= 0f) 1f else -1f
                val nx = ((x.toFloat() / w) + vx * d * -sign).coerceIn(0f, 0.9999f)
                val ny = ((y.toFloat() / h) + vy * d * -sign).coerceIn(0f, 0.9999f)
                out[y * w + x] = pix[(ny * h).toInt().coerceIn(0, h - 1) * w + (nx * w).toInt().coerceIn(0, w - 1)]
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyPinchBulge2(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val (cxOff, cyOff) = propVec2(fx, "centerPoint", t, 0f, 0f)
        val strength = propFloat(fx, "strength", t, -0.9f).coerceIn(-1f, 1f)
        val radius = propFloat(fx, "radius", t, 0.3f).coerceAtLeast(0.001f)
        val w = src.width
        val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val aspect = w.toFloat() / h.coerceAtLeast(1)
        val cx = 0.5f + cxOff / 1000f
        val cy = 0.5f - cyOff / 1000f
        for (y in 0 until h) {
            val uy = y.toFloat() / h - cy
            for (x in 0 until w) {
                var ux = (x.toFloat() / w - cx) * aspect
                var vy = uy
                val dist = hypot(ux, vy)
                if (dist in 0.0001f..radius) {
                    val p = dist / radius
                    val factor = if (strength > 0f) {
                        val s = smoothstep(0f, radius / dist, p)
                        1f + (s - 1f) * strength * 0.75f
                    } else {
                        val pw = p.pow(1f + strength * 0.75f) * radius / dist
                        1f + (pw - 1f) * (1f - p)
                    }
                    ux *= factor
                    vy *= factor
                }
                val sx = (ux / aspect + cx) * w
                val sy = (vy + cy) * h
                out[y * w + x] = if (sx < 0f || sy < 0f || sx >= w || sy >= h) 0
                else pix[sy.toInt().coerceIn(0, h - 1) * w + sx.toInt().coerceIn(0, w - 1)]
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyBulgeSimple(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val (cxNorm, cyNorm) = propVec2(fx, "center", t, 0.5f, 0.5f)
        val strength = propFloat(fx, "strength", t, 0.3f).coerceIn(-1f, 1f)
        val radius = propFloat(fx, "radius", t, 0.5f).coerceAtLeast(0.01f)
        val w = src.width
        val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val cx = cxNorm * w
        val cy = cyNorm * h
        val rPx = radius * min(w, h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val dx = x - cx
                val dy = y - cy
                val d = hypot(dx, dy)
                val f = if (d < rPx) 1f + strength * smoothstep(rPx, 0f, d) else 1f
                val sx = (cx + dx * f).toInt().coerceIn(0, w - 1)
                val sy = (cy + dy * f).toInt().coerceIn(0, h - 1)
                out[y * w + x] = pix[sy * w + sx]
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyHalftoneDots(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val amount = propFloat(fx, "amount", t, 100f).coerceAtLeast(1f)
        val strength = propFloat(fx, "strength", t, 0.5f).coerceIn(0f, 1f)
        val rad = Math.toRadians(propFloat(fx, "angle", t, 45f).toDouble())
        val phase = propFloat(fx, "phase", t, 0.5f)
        val c1 = propColor(fx, "color1", t, 0xFF113355.toInt())
        val c2 = propColor(fx, "color2", t, 0xFFFFEEDD.toInt())
        val cs = cos(rad).toFloat()
        val sn = sin(rad).toFloat()
        val r1 = (c1 ushr 16) and 0xFF; val g1 = (c1 ushr 8) and 0xFF; val b1 = c1 and 0xFF
        val r2 = (c2 ushr 16) and 0xFF; val g2 = (c2 ushr 8) and 0xFF; val b2 = c2 and 0xFF

        val w = src.width
        val h = src.height
        val aspect = h.toFloat() / w.coerceAtLeast(1)
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val scale = (amount * 0.25f).coerceIn(4f, 120f)
        for (y in 0 until h) {
            val ny = (y.toFloat() / h - 0.5f) * aspect
            for (x in 0 until w) {
                val nx = x.toFloat() / w - 0.5f
                val rx = nx * cs + ny * sn
                val ry = -nx * sn + ny * cs
                val my = ry * scale
                val rowIdx = kotlin.math.floor(my + 0.5f)
                val distY = (my - rowIdx)
                val xOff = if (abs(rowIdx.toInt()) % 2 == 1) phase else 0f
                val mx = rx * scale + xOff
                val distX = mx - kotlin.math.floor(mx + 0.5f)
                val srcP = pix[y * w + x]
                val a = (srcP ushr 24) and 0xFF
                if (a == 0) { out[y * w + x] = 0; continue }
                val lum = (((srcP ushr 16) and 0xFF) * 0.2126f + ((srcP ushr 8) and 0xFF) * 0.7152f + (srcP and 0xFF) * 0.0722f) / 255f
                val d = hypot(distX, distY)
                val p = smoothstep(0.4f, 0.6f, lum + (1f - a / 255f) + d * 0.5f + strength - 0.5f)
                val or = (r1 + (r2 - r1) * p).roundToInt().coerceIn(0, 255)
                val og = (g1 + (g2 - g1) * p).roundToInt().coerceIn(0, 255)
                val ob = (b1 + (b2 - b1) * p).roundToInt().coerceIn(0, 255)
                out[y * w + x] = (a shl 24) or (or shl 16) or (og shl 8) or ob
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyHalftoneSimple(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val cell = propFloat(fx, "cell", t, 10f).coerceAtLeast(2f)
        val colored = propBool(fx, "colored", t, true)
        val w = src.width
        val h = src.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val half = cell * 0.5f
        var y = 0f
        while (y < h) {
            var x = 0f
            while (x < w) {
                val col = src.getPixel((x + half).toInt().coerceIn(0, w - 1), (y + half).toInt().coerceIn(0, h - 1))
                val a = Color.alpha(col)
                if (a > 0) {
                    val lum = (Color.red(col) * 0.2126f + Color.green(col) * 0.7152f + Color.blue(col) * 0.0722f) / 255f
                    val r = half * sqrt((1f - lum).coerceIn(0f, 1f))
                    p.color = if (colored) col else Color.argb(a, 0, 0, 0)
                    c.drawCircle(x + half, y + half, r, p)
                }
                x += cell
            }
            y += cell
        }
        return out
    }

    private fun applyInvert(src: Bitmap, amount: Float, invertAlpha: Boolean): Bitmap {
        val k = amount.coerceIn(0f, 1f)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        for (i in pix.indices) {
            val p = pix[i]
            val a = (p ushr 24) and 0xFF
            val r = (p ushr 16) and 0xFF
            val g = (p ushr 8) and 0xFF
            val b = p and 0xFF
            val na = if (invertAlpha) (a + ((255 - a) - a) * k).roundToInt().coerceIn(0, 255) else a
            val nr = (r + ((255 - r) - r) * k).roundToInt().coerceIn(0, 255)
            val ng = (g + ((255 - g) - g) * k).roundToInt().coerceIn(0, 255)
            val nb = (b + ((255 - b) - b) * k).roundToInt().coerceIn(0, 255)
            pix[i] = (na shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyExposure(src: Bitmap, gain: Float, offset: Float, gamma: Float): Bitmap {
        val invGamma = 1f / gamma
        val lut = IntArray(256) { i ->
            val lin = ((i / 255f) * gain + offset / 255f).coerceIn(0f, 1f)
            (lin.pow(invGamma) * 255f).roundToInt().coerceIn(0, 255)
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

    private fun applyTintDual(src: Bitmap, fx: XmlNode, t: Float): Bitmap {
        val amount = propFloat(fx, "amount", t, 1f).coerceIn(0f, 1f)
        val hasShadow = fx.effectProperty("shadowColor") != null
        if (!hasShadow) {
            val tint = propColor(fx, "color", t, 0xFF00AAFF.toInt())
            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            val c = Canvas(out); c.drawBitmap(src, 0f, 0f, null)
            c.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), Paint().apply {
                color = Color.argb((amount * 255f).roundToInt(), Color.red(tint), Color.green(tint), Color.blue(tint))
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
            })
            return out
        }
        val sh = propColor(fx, "shadowColor", t, 0xFF000000.toInt())
        val hi = propColor(fx, "highlightColor", t, 0xFFFFFFFF.toInt())
        val sr = Color.red(sh); val sg = Color.green(sh); val sb = Color.blue(sh)
        val hr = Color.red(hi); val hg = Color.green(hi); val hb = Color.blue(hi)
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        for (i in pix.indices) {
            val p = pix[i]
            val a = p and 0xFF000000.toInt()
            val r = (p ushr 16) and 0xFF; val g = (p ushr 8) and 0xFF; val b = p and 0xFF
            val lum = (r * 0.2126f + g * 0.7152f + b * 0.0722f) / 255f
            val tr = sr + (hr - sr) * lum
            val tg = sg + (hg - sg) * lum
            val tb = sb + (hb - sb) * lum
            val nr = (r + (tr - r) * amount).roundToInt().coerceIn(0, 255)
            val ng = (g + (tg - g) * amount).roundToInt().coerceIn(0, 255)
            val nb = (b + (tb - b) * amount).roundToInt().coerceIn(0, 255)
            pix[i] = a or (nr shl 16) or (ng shl 8) or nb
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applySolid(src: Bitmap, color: Int, amount: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        val p = Paint().apply {
            this.color = Color.argb((amount.coerceIn(0f, 1f) * Color.alpha(color)).roundToInt(), Color.red(color), Color.green(color), Color.blue(color))
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
        c.drawRect(0f, 0f, src.width.toFloat(), src.height.toFloat(), p)
        return out
    }

    private fun applyGlow(src: Bitmap, radius: Int, intensity: Float, color: Int): Bitmap {
        val blur = applyBoxBlur(src, radius, passes = 2)
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            alpha = (intensity * 210f).roundToInt().coerceIn(0, 255)
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply {
                setScale(Color.red(color) / 255f, Color.green(color) / 255f, Color.blue(color) / 255f, 1f)
            })
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        c.drawBitmap(src, 0f, 0f, null)
        c.drawBitmap(blur, 0f, 0f, glowPaint)
        if (blur !== src) blur.recycle()
        return out
    }

    private fun applyVignette(src: Bitmap, amount: Float, radius: Float = 1f, softness: Float = 0.5f, roundness: Float = 1f): Bitmap {
        val w = src.width
        val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val invW = 2f / w.coerceAtLeast(1)
        val invH = 2f / h.coerceAtLeast(1)
        val edge0 = radius - softness
        val edgeSpan = (2f * softness).coerceAtLeast(0.001f)
        for (y in 0 until h) {
            val ny = (y + 0.5f) * invH - 1f
            val ay = abs(ny)
            val nySq = ny * ny
            val row = y * w
            for (x in 0 until w) {
                val p = pix[row + x]
                val a = (p ushr 24) and 0xFF
                if (a == 0) continue
                val nx = (x + 0.5f) * invW - 1f
                val circleDist = sqrt(nx * nx + nySq)
                val rectDist = max(abs(nx), ay)
                val dist = rectDist + (circleDist - rectDist) * roundness
                val u = ((dist - edge0) / edgeSpan).coerceIn(0f, 1f)
                val s = u * u * (3f - 2f * u)
                val vig = (1f - amount * s).coerceIn(0f, 1f)
                val r = (((p ushr 16) and 0xFF) * vig).roundToInt().coerceIn(0, 255)
                val g = (((p ushr 8) and 0xFF) * vig).roundToInt().coerceIn(0, 255)
                val b = ((p and 0xFF) * vig).roundToInt().coerceIn(0, 255)
                pix[row + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyRgbSplit(src: Bitmap, dist: Float, angleDeg: Float): Bitmap {
        val rad = Math.toRadians(angleDeg.toDouble())
        val ox = (cos(rad) * dist).roundToInt()
        val oy = (sin(rad) * dist).roundToInt()
        val w = src.width
        val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val p = pix[row + x]
                val r = (pix[(y - oy).coerceIn(0, h - 1) * w + (x - ox).coerceIn(0, w - 1)] ushr 16) and 0xFF
                val a = (p ushr 24) and 0xFF
                val g = (p ushr 8) and 0xFF
                val b = pix[(y + oy).coerceIn(0, h - 1) * w + (x + ox).coerceIn(0, w - 1)] and 0xFF
                out[row + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyScanlines(src: Bitmap, spacing: Float, intensity: Float, rollPhase: Float): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        val step = spacing.roundToInt().coerceAtLeast(2)
        val offset = ((rollPhase * step * 4f) % step).roundToInt()
        val p = Paint().apply {
            color = Color.argb((intensity * 185f).roundToInt().coerceIn(0, 255), 0, 0, 0)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
        var y = -step + offset
        while (y < src.height) {
            c.drawRect(0f, y.toFloat(), src.width.toFloat(), (y + step / 2f).coerceAtLeast(y + 1f), p)
            y += step
        }
        return out
    }

    private fun applyMirror(src: Bitmap, angleDeg: Float, cxN: Float, cyN: Float): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val rad = Math.toRadians(angleDeg.toDouble())
        val nx = cos(rad).toFloat()
        val ny = sin(rad).toFloat()
        val cx = cxN * w; val cy = cyN * h
        for (y in 0 until h) for (x in 0 until w) {
            val dx = x - cx; val dy = y - cy
            val dot = dx * nx + dy * ny
            if (dot > 0f) {
                val mx = (x - 2f * dot * nx).roundToInt().coerceIn(0, w - 1)
                val my = (y - 2f * dot * ny).roundToInt().coerceIn(0, h - 1)
                out[y * w + x] = pix[my * w + mx]
            } else {
                out[y * w + x] = pix[y * w + x]
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyThreshold(src: Bitmap, th: Float, softness: Float): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val lo = (th - softness * 0.5f).coerceIn(0f, 1f)
        val hi = (th + softness * 0.5f).coerceIn(lo + 0.001f, 1f)
        for (i in pix.indices) {
            val p = pix[i]
            val a = p and 0xFF000000.toInt()
            val lum = (((p ushr 16) and 0xFF) * 0.2126f + ((p ushr 8) and 0xFF) * 0.7152f + (p and 0xFF) * 0.0722f) / 255f
            val v = (smoothstep(lo, hi, lum) * 255f).roundToInt().coerceIn(0, 255)
            pix[i] = a or (v shl 16) or (v shl 8) or v
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyPosterize(src: Bitmap, levels: Int): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val step = 255f / (levels - 1)
        for (i in pix.indices) {
            val p = pix[i]
            val a = p and 0xFF000000.toInt()
            val r = ((((p ushr 16) and 0xFF) / step).roundToInt() * step).roundToInt().coerceIn(0, 255)
            val g = ((((p ushr 8) and 0xFF) / step).roundToInt() * step).roundToInt().coerceIn(0, 255)
            val b = (((p and 0xFF) / step).roundToInt() * step).roundToInt().coerceIn(0, 255)
            pix[i] = a or (r shl 16) or (g shl 8) or b
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyChromaKey(src: Bitmap, key: Int, tolerance: Float, softness: Float): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val kr = (key ushr 16) and 0xFF; val kg = (key ushr 8) and 0xFF; val kb = key and 0xFF
        val tol = tolerance * 441f
        val soft = (softness * 441f).coerceAtLeast(1f)
        for (i in pix.indices) {
            val p = pix[i]
            val a = (p ushr 24) and 0xFF
            if (a == 0) continue
            val dr = ((p ushr 16) and 0xFF) - kr
            val dg = ((p ushr 8) and 0xFF) - kg
            val db = (p and 0xFF) - kb
            val d = sqrt((dr * dr + dg * dg + db * db).toFloat())
            val alphaMul = smoothstep(tol, tol + soft, d)
            pix[i] = ((a * alphaMul).roundToInt().coerceIn(0, 255) shl 24) or (p and 0x00FFFFFF)
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun applyLumaKey(src: Bitmap, th: Float, softness: Float, invert: Boolean): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val lo = (th - softness * 0.5f).coerceIn(0f, 1f)
        val hi = (th + softness * 0.5f).coerceIn(lo + 0.001f, 1f)
        for (i in pix.indices) {
            val p = pix[i]
            val a = (p ushr 24) and 0xFF
            if (a == 0) continue
            val lum = (((p ushr 16) and 0xFF) * 0.2126f + ((p ushr 8) and 0xFF) * 0.7152f + (p and 0xFF) * 0.0722f) / 255f
            val k = smoothstep(lo, hi, lum).let { if (invert) 1f - it else it }
            pix[i] = ((a * k).roundToInt().coerceIn(0, 255) shl 24) or (p and 0x00FFFFFF)
        }
        return Bitmap.createBitmap(pix, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge0 == edge1) return if (x < edge0) 0f else 1f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
