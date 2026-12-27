package app.absentmotion.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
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
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal object ProceduralEffects {
    private fun hash(n: Float): Float = (sin(n * 12.9898f) * 43758.5453f).let { it - floor(it) }
    private fun hash2(x: Float, y: Float): Float = hash(x + y * 78.233f)

    fun apply(id: String, src: Bitmap, fx: XmlNode, t: Float, timeMs: Double): Bitmap? {
        val time = (timeMs / 1000.0).toFloat()
        return when (id) {
            "absent.2dtunnelv2" -> drawTunnel(src, fx, t, time)
            "absent.3dmeteor", "absent.meteor" -> drawMeteors(src, fx, t, time)
            "absent.audiovis" -> drawAudioVis(src, fx, t, time)
            "absent.bokehparralax" -> drawBokeh(src, fx, t, time)
            "absent.cloud2d" -> drawClouds(src, fx, t, time)
            "absent.contourstrips" -> drawContourStrips(src, fx, t, time)
            "absent.cosmicycles", "absent.starconstan" -> drawStarfield(src, fx, t, time)
            "absent.creatormap", "absent.vfx1" -> drawHashPattern(src, fx, t, time)
            "absent.dots2" -> drawDots(src, fx, t, time)
            "absent.energybeam", "absent.lighting" -> drawLightning(src, fx, t, time)
            "absent.featherfalls" -> drawParticles(src, fx, t, time, drift = true, sizeMul = 1.6f)
            "absent.fingerprint" -> drawRings(src, fx, t, time, wavy = true)
            "absent.fireworks" -> drawFireworks(src, fx, t, time)
            "absent.flame" -> drawFlame(src, fx, t, time)
            "absent.floorgrid" -> drawFloorGrid(src, fx, t, time, sun = false)
            "absent.fuji" -> drawFloorGrid(src, fx, t, time, sun = true)
            "absent.galaxy" -> drawGalaxy(src, fx, t, time)
            "absent.glowribbon" -> drawRibbon(src, fx, t, time)
            "absent.hexagonlens" -> drawHexGrid(src, fx, t, time)
            "absent.isolinev2" -> drawRings(src, fx, t, time, wavy = false)
            "absent.jellycubes" -> drawCubes(src, fx, t, time)
            "absent.lightspeed" -> drawLightSpeed(src, fx, t, time)
            "absent.linescape" -> drawLinescape(src, fx, t, time)
            "absent.particle3d", "absent.particlev2", "absent.partx" -> drawParticles(src, fx, t, time, drift = false, sizeMul = 1f)
            "absent.rainbowflares" -> drawRainbowFlares(src, fx, t, time)
            "absent.rockfield" -> drawTerrain(src, fx, t, time, water = false)
            "absent.seascape" -> drawTerrain(src, fx, t, time, water = true)
            "absent.simplegrid" -> drawSimpleGrid(src, fx, t, time)
            "absent.snow" -> drawParticles(src, fx, t, time, drift = true, sizeMul = 0.85f, defaultColor = 0xFFFFFFFF.toInt())
            "absent.sparkfire" -> drawParticles(src, fx, t, time, drift = false, sizeMul = 0.7f, defaultColor = 0xFFFFAA33.toInt())
            "absent.textureflux" -> drawClouds(src, fx, t, time, plasma = true)
            "absent.voronoi2", "absent.voronoi3" -> drawVoronoi(src, fx, t, time, hardEdge = id == "absent.voronoi3")
            else -> null
        }
    }

    private fun overlay(src: Bitmap, draw: (Canvas, Int, Int) -> Unit): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawBitmap(src, 0f, 0f, null)
        draw(c, src.width, src.height)
        return out
    }

    private fun tintColor(fx: XmlNode, t: Float, fallback: Int): Int =
        SoftwareEffects.propColor(fx, "color", t, SoftwareEffects.propColor(fx, "color1", t, fallback))

    private fun speedOf(fx: XmlNode, t: Float): Float =
        SoftwareEffects.propFloat(fx, "speed", t, SoftwareEffects.propFloat(fx, "SPEEED", t, 1f)).coerceIn(-5f, 5f)

    private fun drawTunnel(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val cx = w * 0.5f; val cy = h * 0.5f
        val maxR = hypot(cx, cy)
        val color = tintColor(fx, t, 0xFF44CCFF.toInt())
        val spd = speedOf(fx, t)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(2f, min(w, h) * 0.012f)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }
        val rings = 14
        for (i in 0 until rings) {
            val z = ((i.toFloat() / rings) + time * spd * 0.25f).let { it - floor(it) }
            val r = z * z * maxR * 1.15f
            p.color = Color.argb(((1f - z) * 200f).roundToInt().coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
            c.drawCircle(cx, cy, r, p)
        }
    }

    private fun drawSimpleGrid(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val color = tintColor(fx, t, 0xFFFFFFFF.toInt())
        val step = max(16f, min(w, h) / SoftwareEffects.propFloat(fx, "scale", t, 8f).coerceIn(2f, 24f))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.argb(140, Color.red(color), Color.green(color), Color.blue(color))
            strokeWidth = max(1.5f, step * 0.04f)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        val shift = (time * speedOf(fx, t) * 20f) % step
        var x = shift; while (x < w) { c.drawLine(x, 0f, x, h.toFloat(), p); x += step }
        var y = shift; while (y < h) { c.drawLine(0f, y, w.toFloat(), y, p); y += step }
    }

    private fun drawFloorGrid(src: Bitmap, fx: XmlNode, t: Float, time: Float, sun: Boolean) = overlay(src) { c, w, h ->
        val horizon = h * 0.48f
        val color = tintColor(fx, t, 0xFFFF44CC.toInt())
        if (sun) {
            val sr = min(w, h) * 0.22f
            val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, horizon - sr, 0f, horizon + sr * 0.2f, 0xFFFFE066.toInt(), 0xFFFF2288.toInt(), Shader.TileMode.CLAMP)
            }
            c.drawCircle(w * 0.5f, horizon - sr * 0.15f, sr, sp)
        }
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.argb(200, Color.red(color), Color.green(color), Color.blue(color))
            strokeWidth = max(1.5f, h * 0.004f)
        }
        for (i in -8..8) c.drawLine(w * 0.5f, horizon, w * 0.5f + i * w * 0.16f, h.toFloat(), p)
        val spd = speedOf(fx, t)
        for (i in 0..10) {
            val z = ((i / 10f) + time * spd * 0.35f).let { it - floor(it) }
            val y = horizon + (z * z) * (h - horizon)
            c.drawLine(0f, y, w.toFloat(), y, p)
        }
    }

    private fun drawAudioVis(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val color = tintColor(fx, t, 0xFF55EEFF.toInt())
        val bars = 32
        val bw = w.toFloat() / bars
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        for (i in 0 until bars) {
            val v = 0.2f + 0.7f * abs(sin(time * 4.5f + i * 0.45f) * cos(time * 2.1f + i * 0.17f))
            val bh = v * h * 0.45f
            c.drawRect(i * bw + bw * 0.15f, h * 0.5f - bh * 0.5f, (i + 1) * bw - bw * 0.15f, h * 0.5f + bh * 0.5f, p)
        }
    }

    private fun drawBokeh(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val color = tintColor(fx, t, 0xFFFFDDAA.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }
        for (i in 0 until 24) {
            val px = ((hash(i + 1f) + time * speedOf(fx, t) * 0.04f * (hash(i + 9f) - 0.5f)).let { it - floor(it) }) * w
            val py = ((hash(i + 37f) + time * speedOf(fx, t) * 0.03f * (hash(i + 51f) - 0.5f)).let { it - floor(it) }) * h
            val r = min(w, h) * (0.04f + hash(i + 91f) * 0.09f)
            p.color = Color.argb((45 + hash(i + 17f) * 75).roundToInt(), Color.red(color), Color.green(color), Color.blue(color))
            c.drawCircle(px, py, r, p)
        }
    }

    private fun drawParticles(src: Bitmap, fx: XmlNode, t: Float, time: Float, drift: Boolean, sizeMul: Float, defaultColor: Int = 0xFFCCEEFF.toInt()) = overlay(src) { c, w, h ->
        val color = tintColor(fx, t, defaultColor)
        val spd = speedOf(fx, t)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }
        for (i in 0 until 64) {
            val x0 = hash(i + 3.1f)
            val y0 = hash(i + 17.7f)
            val px = ((x0 + if (drift) sin(time * spd + i) * 0.06f else (hash(i + 5f) - 0.5f) * time * spd * 0.15f).let { it - floor(it) }) * w
            val py = ((y0 + time * spd * (0.12f + hash(i + 23f) * 0.2f) * if (drift) 1f else -1f).let { it - floor(it) }) * h
            val r = max(1.5f, min(w, h) * (0.005f + hash(i + 41f) * 0.01f) * sizeMul)
            p.color = Color.argb((90 + hash(i + 7f) * 140).roundToInt(), Color.red(color), Color.green(color), Color.blue(color))
            c.drawCircle(px, py, r, p)
        }
    }

    private fun drawStarfield(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }
        val spd = speedOf(fx, t)
        for (i in 0 until 90) {
            val px = hash(i + 1.3f) * w
            val py = hash(i + 4.9f) * h
            val twinkle = 0.35f + 0.65f * abs(sin(time * spd * 2.5f + i * 1.9f))
            val r = max(1f, min(w, h) * (0.002f + hash(i + 8f) * 0.007f))
            p.color = Color.argb((twinkle * 235f).roundToInt(), 255, 255, 255)
            c.drawCircle(px, py, r, p)
        }
    }

    private fun drawLightSpeed(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val cx = w * 0.5f; val cy = h * 0.5f
        val maxR = hypot(cx, cy)
        val color = tintColor(fx, t, 0xFF88DDFF.toInt())
        val spd = speedOf(fx, t)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = max(1.5f, min(w, h) * 0.005f)
            strokeCap = Paint.Cap.ROUND
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }
        for (i in 0 until 48) {
            val ang = hash(i + 2f) * 2f * PI.toFloat()
            val z = (hash(i + 15f) + time * spd * 0.7f).let { it - floor(it) }
            val r0 = z * maxR * 0.9f
            val r1 = min(maxR, r0 + maxR * (0.08f + z * 0.22f))
            p.color = Color.argb((z * 210f).roundToInt(), Color.red(color), Color.green(color), Color.blue(color))
            c.drawLine(cx + cos(ang) * r0, cy + sin(ang) * r0, cx + cos(ang) * r1, cy + sin(ang) * r1, p)
        }
    }

    private fun drawMeteors(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val color = tintColor(fx, t, 0xFFFF9944.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
        for (i in 0 until 12) {
            val prog = (hash(i + 3f) + time * speedOf(fx, t) * 0.45f).let { it - floor(it) }
            val sx = (hash(i + 29f) * 1.2f - 0.1f) * w + prog * w * 0.45f
            val sy = -0.1f * h + prog * h * 1.3f
            val len = min(w, h) * (0.1f + hash(i + 7f) * 0.15f)
            p.strokeWidth = max(2f, min(w, h) * 0.008f)
            p.color = Color.argb(((1f - abs(prog * 2f - 1f)) * 220f).roundToInt(), Color.red(color), Color.green(color), Color.blue(color))
            c.drawLine(sx, sy, sx - len * 0.6f, sy - len, p)
        }
    }

    private fun drawFireworks(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = max(2f, min(w, h) * 0.005f); strokeCap = Paint.Cap.ROUND; xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
        for (b in 0 until 3) {
            val age = (time * 0.8f + b * 0.33f).let { it - floor(it) }
            val cx = (0.25f + hash(b + 11f) * 0.5f) * w
            val cy = (0.25f + hash(b + 23f) * 0.4f) * h
            val col = Color.HSVToColor(floatArrayOf((hash(b + 5f) * 360f + time * 30f) % 360f, 0.9f, 1f))
            val rad = age * min(w, h) * 0.32f
            p.color = Color.argb(((1f - age) * 235f).roundToInt(), Color.red(col), Color.green(col), Color.blue(col))
            for (i in 0 until 20) {
                val a = (i / 20f) * 2f * PI.toFloat()
                c.drawLine(cx + cos(a) * rad * 0.7f, cy + sin(a) * rad * 0.7f, cx + cos(a) * rad, cy + sin(a) * rad, p)
            }
        }
    }

    private fun drawFlame(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
        for (i in 0 until 10) {
            val x = w * (0.25f + i / 18f) + sin(time * 5f + i) * w * 0.03f
            val r = min(w, h) * (0.14f + 0.06f * sin(time * 6f + i * 1.4f))
            val cy = h * (0.85f - 0.1f * abs(cos(time * 3.5f + i)))
            p.shader = RadialGradient(x, cy, r, intArrayOf(0xAAFFEE66.toInt(), 0x77FF5500, Color.TRANSPARENT), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
            c.drawCircle(x, cy, r, p)
        }
    }

    private fun drawLightning(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val color = tintColor(fx, t, 0xFF88EEFF.toInt())
        val seed = floor(time * 12f)
        val path = Path()
        val segs = 14
        for (i in 0..segs) {
            val f = i.toFloat() / segs
            val x = f * w
            val y = h * 0.5f + (if (i == 0 || i == segs) 0f else (hash(i + seed * 3.7f) - 0.5f) * h * 0.35f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = max(6f, h * 0.025f); strokeJoin = Paint.Join.ROUND
            this.color = Color.argb(110, Color.red(color), Color.green(color), Color.blue(color))
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }
        val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = max(2f, h * 0.008f); strokeJoin = Paint.Join.ROUND
            this.color = 0xFFFFFFFF.toInt()
        }
        c.drawPath(path, glow); c.drawPath(path, core)
    }

    private fun drawGalaxy(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val cx = w * 0.5f; val cy = h * 0.5f
        val maxR = min(w, h) * 0.45f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
        for (i in 0 until 120) {
            val frac = i / 120f
            val arm = (i % 3) * (2f * PI.toFloat() / 3f)
            val a = arm + frac * 5f + time * speedOf(fx, t) * 0.5f
            val r = frac * maxR
            val col = if (i % 2 == 0) 0xFF88AAFF.toInt() else 0xFFFF88DD.toInt()
            p.color = Color.argb(((1f - frac * 0.5f) * 180f).roundToInt(), Color.red(col), Color.green(col), Color.blue(col))
            c.drawCircle(cx + cos(a) * r, cy + sin(a) * r, max(2f, (1f - frac * 0.6f) * min(w, h) * 0.014f), p)
        }
    }

    private fun drawRibbon(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val color = tintColor(fx, t, 0xFFFF44CC.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = max(4f, h * 0.02f)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }
        for (r in 0 until 3) {
            val path = Path()
            for (x in 0..w step max(4, w / 40)) {
                val nx = x.toFloat() / w
                val y = h * 0.5f + sin(nx * 6f + time * speedOf(fx, t) * 2f + r * 0.8f) * h * 0.2f
                if (x == 0) path.moveTo(x.toFloat(), y) else path.lineTo(x.toFloat(), y)
            }
            p.color = Color.argb(120 - r * 25, Color.red(color), Color.green(color), Color.blue(color))
            c.drawPath(path, p)
        }
    }

    private fun drawClouds(src: Bitmap, fx: XmlNode, t: Float, time: Float, plasma: Boolean = false) = overlay(src) { c, w, h ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }
        for (i in 0 until 16) {
            val cx = ((hash(i + 2.3f) + time * 0.03f * speedOf(fx, t)).let { it - floor(it) }) * w
            val cy = hash(i + 7.1f) * h
            val r = min(w, h) * (0.22f + hash(i + 13f) * 0.24f)
            val col = if (plasma) Color.HSVToColor(floatArrayOf((hash(i + 1f) * 360f + time * 40f) % 360f, 0.8f, 1f)) else tintColor(fx, t, 0xFFCCDDEE.toInt())
            p.shader = RadialGradient(cx, cy, r, intArrayOf(Color.argb(65, Color.red(col), Color.green(col), Color.blue(col)), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r, p)
        }
    }

    private fun drawDots(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val color = tintColor(fx, t, 0xFFFFFFFF.toInt())
        val step = max(12f, min(w, h) / 16f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb(165, Color.red(color), Color.green(color), Color.blue(color)) }
        var y = step * 0.5f
        while (y < h) {
            var x = step * 0.5f
            while (x < w) {
                val r = step * (0.14f + 0.14f * abs(sin(x * 0.03f + y * 0.02f + time * speedOf(fx, t))))
                c.drawCircle(x, y, r, p)
                x += step
            }
            y += step
        }
    }

    private fun drawHexGrid(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val color = tintColor(fx, t, 0xFF66DDFF.toInt())
        val r = max(14f, min(w, h) / 10f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = max(1.5f, r * 0.06f)
            this.color = Color.argb(145, Color.red(color), Color.green(color), Color.blue(color))
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        val dx = r * 1.5f; val dy = r * sqrt(3f)
        var col = 0; var x = 0f
        while (x < w + r) {
            var y = if (col % 2 == 0) 0f else dy * 0.5f
            while (y < h + r) {
                val path = Path()
                for (k in 0..5) {
                    val a = Math.toRadians((k * 60).toDouble())
                    val px = x + cos(a).toFloat() * r * 0.92f
                    val py = y + sin(a).toFloat() * r * 0.92f
                    if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                c.drawPath(path, p)
                y += dy
            }
            x += dx; col++
        }
    }

    private fun drawRings(src: Bitmap, fx: XmlNode, t: Float, time: Float, wavy: Boolean) = overlay(src) { c, w, h ->
        val cx = w * 0.5f; val cy = h * 0.5f
        val color = tintColor(fx, t, 0xFFEEE8D5.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = max(1.5f, min(w, h) * 0.006f)
            this.color = Color.argb(150, Color.red(color), Color.green(color), Color.blue(color))
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        val maxR = hypot(cx, cy)
        val step = max(8f, maxR / 18f)
        var r = step
        while (r < maxR) {
            val path = Path()
            for (k in 0..48) {
                val a = k / 48f * 2f * PI.toFloat()
                val rr = r + if (wavy) sin(a * 6f + r * 0.05f + time) * step * 0.35f else 0f
                val px = cx + cos(a) * rr * (if (wavy) 0.78f else 1f)
                val py = cy + sin(a) * rr
                if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close(); c.drawPath(path, p)
            r += step
        }
    }

    private fun drawContourStrips(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val color = tintColor(fx, t, 0xFFFFFFFF.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = max(2f, h * 0.01f)
            this.color = Color.argb(140, Color.red(color), Color.green(color), Color.blue(color))
        }
        for (i in 0 until 12) {
            val y0 = (i + 0.5f) * h / 12f
            val path = Path()
            for (x in 0..w step max(6, w / 30)) {
                val y = y0 + sin(x * 0.025f + i * 0.9f + time * speedOf(fx, t)) * h * 0.04f
                if (x == 0) path.moveTo(x.toFloat(), y) else path.lineTo(x.toFloat(), y)
            }
            c.drawPath(path, p)
        }
    }

    private fun drawCubes(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val color = tintColor(fx, t, 0xFF66EECC.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }
        val step = max(20f, min(w, h) / 7f)
        var y = step * 0.5f
        while (y < h) {
            var x = step * 0.5f
            while (x < w) {
                val s = step * (0.35f + 0.18f * sin(x * 0.03f + y * 0.02f + time * 2.5f))
                p.color = Color.argb(120, Color.red(color), Color.green(color), Color.blue(color))
                c.drawRoundRect(x - s, y - s, x + s, y + s, s * 0.25f, s * 0.25f, p)
                x += step
            }
            y += step
        }
    }

    private fun drawLinescape(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val color = tintColor(fx, t, 0xFF88CCFF.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = max(1.5f, h * 0.005f)
            this.color = Color.argb(165, Color.red(color), Color.green(color), Color.blue(color))
        }
        for (i in 0 until 14) {
            val baseY = h * (0.25f + i * 0.055f)
            val path = Path()
            for (x in 0..w step max(6, w / 36)) {
                val nx = x.toFloat() / w - 0.5f
                val peak = sin(nx * 10f + time * 1.5f + i * 0.4f) * cos(nx * 4f - i * 0.2f)
                val y = baseY - abs(peak) * h * 0.14f
                if (x == 0) path.moveTo(x.toFloat(), y) else path.lineTo(x.toFloat(), y)
            }
            c.drawPath(path, p)
        }
    }

    private fun drawRainbowFlares(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }
        for (i in 0 until 6) {
            val f = i / 5f
            val x = w * (0.15f + f * 0.7f) + sin(time + i) * w * 0.04f
            val y = h * (0.2f + f * 0.6f)
            val r = min(w, h) * (0.12f + (i % 3) * 0.06f)
            val col = Color.HSVToColor(floatArrayOf((f * 300f + time * 40f) % 360f, 0.9f, 1f))
            p.shader = RadialGradient(x, y, r, intArrayOf(Color.argb(120, Color.red(col), Color.green(col), Color.blue(col)), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            c.drawCircle(x, y, r, p)
        }
    }

    private fun drawTerrain(src: Bitmap, fx: XmlNode, t: Float, time: Float, water: Boolean) = overlay(src) { c, w, h ->
        val topCol = if (water) 0xFF005588.toInt() else 0xFF554433.toInt()
        val botCol = if (water) 0xFF22AACC.toInt() else 0xFFAA8866.toInt()
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, h * 0.4f, 0f, h.toFloat(), topCol, botCol, Shader.TileMode.CLAMP)
            alpha = 170
        }
        val path = Path().apply { moveTo(0f, h.toFloat()) }
        for (x in 0..w step max(8, w / 30)) {
            val nx = x.toFloat() / w
            val y = h * 0.55f + sin(nx * 8f + time * speedOf(fx, t) * (if (water) 2.5f else 0.3f)) * h * 0.1f + cos(nx * 17f) * h * 0.04f
            path.lineTo(x.toFloat(), y)
        }
        path.lineTo(w.toFloat(), h.toFloat()); path.close()
        c.drawPath(path, p)
    }

    private fun drawHashPattern(src: Bitmap, fx: XmlNode, t: Float, time: Float) = overlay(src) { c, w, h ->
        val cell = max(16, min(w, h) / 14)
        val p = Paint()
        val seed = floor(time * speedOf(fx, t) * 4f)
        for (y in 0 until h step cell) {
            for (x in 0 until w step cell) {
                val v = hash2(x.toFloat(), y.toFloat() + seed)
                p.color = Color.argb((v * 95f).roundToInt(), (v * 255f).roundToInt(), ((1f - v) * 200f).roundToInt(), 255)
                c.drawRect(x.toFloat(), y.toFloat(), (x + cell).toFloat(), (y + cell).toFloat(), p)
            }
        }
    }

    private fun drawVoronoi(src: Bitmap, fx: XmlNode, t: Float, time: Float, hardEdge: Boolean): Bitmap {
        val w = src.width; val h = src.height
        val pix = IntArray(w * h); src.getPixels(pix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        val cells = 12
        val ptsX = FloatArray(cells) { (hash(it + 1f) + 0.08f * sin(time + it)) * w }
        val ptsY = FloatArray(cells) { (hash(it + 19f) + 0.08f * cos(time * 0.8f + it)) * h }
        for (y in 0 until h) {
            for (x in 0 until w) {
                var d1 = Float.MAX_VALUE; var d2 = Float.MAX_VALUE; var best = 0
                for (i in 0 until cells) {
                    val dx = x - ptsX[i]; val dy = y - ptsY[i]
                    val d = dx * dx + dy * dy
                    if (d < d1) { d2 = d1; d1 = d; best = i } else if (d < d2) d2 = d
                }
                val sx = ptsX[best].roundToInt().coerceIn(0, w - 1)
                val sy = ptsY[best].roundToInt().coerceIn(0, h - 1)
                val edge = if (hardEdge && sqrt(d2) - sqrt(d1) < 3f) 0xFFFFFFFF.toInt() else pix[sy * w + sx]
                out[y * w + x] = edge
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }
}
