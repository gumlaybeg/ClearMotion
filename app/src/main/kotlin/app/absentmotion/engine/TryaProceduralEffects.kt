package app.absentmotion.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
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
import kotlin.math.roundToInt
import kotlin.math.sin

internal object TryaProceduralEffects {
    private fun hash(n: Float): Float = (sin(n * 12.9898f) * 43758.5453f).let { it - floor(it) }
    private fun f(fx: XmlNode, name: String, t: Float, def: Float): Float = SoftwareEffects.propFloat(fx, name, t, def)
    private fun col(fx: XmlNode, name: String, t: Float, def: Int): Int = SoftwareEffects.propColor(fx, name, t, def)

    fun apply(id: String, src: Bitmap, fx: XmlNode, t: Float, time: Float): Bitmap? {
        return when (id) {
            "absent.2dtunnel", "absent.hightechtunnel", "absent.glowtunnels" ->
                drawTunnel(src, col(fx, "color", t, 0xFF33DDFF.toInt()), time, id == "absent.hightechtunnel")
            "absent.aurora", "absent.ribbon", "absent.wingsline" ->
                drawAurora(src, col(fx, "color", t, 0xFF44FFBB.toInt()), time)
            "absent.badsignal", "absent.cleancrt", "absent.tvanalogue" ->
                drawCrt(src, time, noise = id != "absent.cleancrt")
            "absent.blocknoise2", "absent.fractaltexture", "absent.warptexture", "absent.metaltexture" ->
                drawNoiseTexture(src, col(fx, "color", t, 0xFF88AAFF.toInt()), time, id == "absent.blocknoise2")
            "absent.bubble" ->
                drawBokehCircles(src, col(fx, "color", t, 0xFF99EEFF.toInt()), time, hollow = true)
            "absent.clouds3", "absent.volumetricclouds", "absent.smokeparticle" ->
                drawClouds(src, col(fx, "color", t, 0xFFFFFFFF.toInt()), time)
            "absent.constellation", "absent.dna", "absent.fencingwire", "absent.colorgrid", "absent.newcolorgrid", "absent.grid2" ->
                drawGridNetwork(src, col(fx, "color", t, 0xFF66CCFF.toInt()), time, mesh = id == "absent.constellation" || id == "absent.dna")
            "absent.dotsfield", "absent.simplestars2", "absent.snowreal", "absent.raindropsfloor" ->
                drawParticles(src, col(fx, "color", t, 0xFFFFFFFF.toInt()), time, drift = id == "absent.snowreal" || id == "absent.raindropsfloor")
            "absent.eclipse", "absent.star", "absent.starburst", "absent.glintx" ->
                drawBurst(src, col(fx, "color", t, 0xFFFFDD88.toInt()), time, eclipse = id == "absent.eclipse")
            "absent.irridescence2", "absent.synthwave" ->
                drawGradientGlow(src, if (id == "absent.synthwave") 0xFFFF33AA.toInt() else 0xFF44FFEE.toInt(), 0xFF4422FF.toInt())
            "absent.lightningflash", "absent.lightsaber" ->
                drawBeam(src, col(fx, "color", t, 0xFF55CCFF.toInt()), time, saber = id == "absent.lightsaber")
            "absent.matrixcode" -> drawMatrixRain(src, col(fx, "color", t, 0xFF22FF66.toInt()), time)
            "absent.newfireworks", "absent.newtrails", "absent.trails", "absent.smoothspeedlines" ->
                drawRadialStreaks(src, col(fx, "color", t, 0xFFFFAA33.toInt()), time)
            "absent.stripes", "absent.isoline" -> drawStripes(src, col(fx, "color", t, 0xFFEEEEEE.toInt()), time)
            "absent.drowned", "absent.paperburn" ->
                drawOverlayTint(src, if (id == "absent.drowned") 0xFF005588.toInt() else 0xFFAA4411.toInt(), f(fx, "strength", t, 0.5f))
            else -> null
        }
    }

    private fun overlay(src: Bitmap, draw: (Canvas, Int, Int) -> Unit): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(out); c.drawBitmap(src, 0f, 0f, null)
        draw(c, src.width, src.height)
        return out
    }

    private fun drawTunnel(src: Bitmap, color: Int, time: Float, hex: Boolean) = overlay(src) { c, w, h ->
        val cx = w * 0.5f; val cy = h * 0.5f; val maxR = hypot(cx, cy)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = max(2f, min(w, h) * 0.012f)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }
        for (i in 0 until 12) {
            val z = ((i / 12f) + time * 0.3f).let { it - floor(it) }
            p.color = Color.argb(((1f - z) * 210f).roundToInt().coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
            val r = z * z * maxR * 1.15f
            if (hex) c.drawRect(cx - r, cy - r, cx + r, cy + r, p) else c.drawCircle(cx, cy, r, p)
        }
    }

    private fun drawAurora(src: Bitmap, color: Int, time: Float) = overlay(src) { c, w, h ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), color, 0xFF8833FF.toInt(), Shader.TileMode.CLAMP)
            style = Paint.Style.STROKE; strokeWidth = max(6f, h * 0.06f)
            alpha = 110; xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        for (band in 0 until 3) {
            var x = 0f; val baseY = h * (0.28f + band * 0.18f)
            while (x < w) {
                val y1 = baseY + sin(x * 0.015f + time * 1.5f + band) * h * 0.08f
                val y2 = baseY + sin((x + 20f) * 0.015f + time * 1.5f + band) * h * 0.08f
                c.drawLine(x, y1, x + 20f, y2, p)
                x += 20f
            }
        }
    }

    private fun drawCrt(src: Bitmap, time: Float, noise: Boolean) = overlay(src) { c, w, h ->
        val p = Paint().apply { color = Color.argb(70, 0, 0, 0); xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }
        var y = 0; while (y < h) { c.drawRect(0f, y.toFloat(), w.toFloat(), y + 2f, p); y += 5 }
        if (noise) {
            p.color = Color.argb(55, 255, 255, 255)
            for (k in 0 until 8) {
                val sy = hash(k * 7.3f + floor(time * 6f)) * h
                c.drawRect(0f, sy, w.toFloat(), sy + 3f, p)
            }
        }
    }

    private fun drawNoiseTexture(src: Bitmap, color: Int, time: Float, blocky: Boolean) = overlay(src) { c, w, h ->
        val step = if (blocky) max(10, min(w, h) / 14) else max(6, min(w, h) / 22)
        val p = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP) }
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val a = (hash(x * 0.31f + y * 0.17f + floor(time * 3f)) * 90f).roundToInt()
                p.color = Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
                c.drawRect(x.toFloat(), y.toFloat(), (x + step).toFloat(), (y + step).toFloat(), p)
                x += step
            }
            y += step
        }
    }

    private fun drawBokehCircles(src: Bitmap, color: Int, time: Float, hollow: Boolean) = overlay(src) { c, w, h ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = if (hollow) Paint.Style.STROKE else Paint.Style.FILL
            strokeWidth = 3f
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        for (i in 0 until 18) {
            val x = hash(i * 3.7f) * w
            val y = ((hash(i * 5.9f) + time * 0.08f) % 1f) * h
            val r = (0.03f + hash(i * 2.1f) * 0.07f) * min(w, h)
            p.color = Color.argb(110, Color.red(color), Color.green(color), Color.blue(color))
            c.drawCircle(x, y, r, p)
        }
    }

    private fun drawClouds(src: Bitmap, color: Int, time: Float) = overlay(src) { c, w, h ->
        for (i in 0 until 10) {
            val cx = ((hash(i * 4.3f) + time * 0.04f) % 1.2f - 0.1f) * w
            val cy = hash(i * 8.1f) * h
            val r = min(w, h) * (0.22f + hash(i * 1.9f) * 0.2f)
            val p = Paint().apply {
                shader = RadialGradient(cx, cy, r, Color.argb(90, Color.red(color), Color.green(color), Color.blue(color)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            }
            c.drawCircle(cx, cy, r, p)
        }
    }

    private fun drawGridNetwork(src: Bitmap, color: Int, time: Float, mesh: Boolean) = overlay(src) { c, w, h ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.argb(150, Color.red(color), Color.green(color), Color.blue(color))
            strokeWidth = 2f; xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        if (mesh) {
            val pts = Array(14) { i -> hash(i * 2.3f + time * 0.05f) * w to hash(i * 4.7f + time * 0.05f) * h }
            for (i in pts.indices) {
                c.drawCircle(pts[i].first, pts[i].second, 4f, p)
                for (j in i + 1 until pts.size) {
                    if (hypot(pts[i].first - pts[j].first, pts[i].second - pts[j].second) < min(w, h) * 0.35f)
                        c.drawLine(pts[i].first, pts[i].second, pts[j].first, pts[j].second, p)
                }
            }
        } else {
            val step = max(18, min(w, h) / 10)
            var x = 0; while (x <= w) { c.drawLine(x.toFloat(), 0f, x.toFloat(), h.toFloat(), p); x += step }
            var y = 0; while (y <= h) { c.drawLine(0f, y.toFloat(), w.toFloat(), y.toFloat(), p); y += step }
        }
    }

    private fun drawParticles(src: Bitmap, color: Int, time: Float, drift: Boolean) = overlay(src) { c, w, h ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.argb(210, Color.red(color), Color.green(color), Color.blue(color))
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        for (i in 0 until 48) {
            val x = (hash(i * 1.7f) + if (drift) sin(time + i) * 0.03f else 0f) * w
            val y = ((hash(i * 3.1f) + if (drift) time * 0.25f else 0f) % 1f) * h
            val r = max(1.5f, hash(i * 9.2f) * min(w, h) * 0.014f)
            c.drawCircle(x, y, r, p)
        }
    }

    private fun drawBurst(src: Bitmap, color: Int, time: Float, eclipse: Boolean) = overlay(src) { c, w, h ->
        val cx = w * 0.5f; val cy = h * 0.5f; val r = min(w, h) * 0.32f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, r * 1.4f, color, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }
        c.drawCircle(cx, cy, r * 1.4f, p)
        if (eclipse) {
            c.drawCircle(cx, cy, r * 0.55f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.BLACK })
        } else {
            val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; strokeWidth = 3f; xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }
            for (k in 0 until 8) {
                val a = k * (PI / 4.0) + time * 0.25
                c.drawLine(cx, cy, cx + cos(a).toFloat() * r * 1.6f, cy + sin(a).toFloat() * r * 1.6f, lp)
            }
        }
    }

    private fun drawGradientGlow(src: Bitmap, c1: Int, c2: Int) = overlay(src) { c, w, h ->
        val p = Paint().apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), c1, c2, Shader.TileMode.CLAMP)
            alpha = 115; xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    }

    private fun drawBeam(src: Bitmap, color: Int, time: Float, saber: Boolean) = overlay(src) { c, w, h ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; strokeWidth = if (saber) max(6f, min(w, h) * 0.03f) else 4f
            strokeCap = Paint.Cap.ROUND; xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }
        if (saber) {
            c.drawLine(w * 0.15f, h * 0.85f, w * 0.85f, h * 0.15f, p)
            p.color = Color.WHITE; p.strokeWidth *= 0.4f
            c.drawLine(w * 0.15f, h * 0.85f, w * 0.85f, h * 0.15f, p)
        } else {
            var x = w * 0.5f; var y = 0f
            while (y < h) {
                val nx = x + (hash(y + floor(time * 8f)) - 0.5f) * w * 0.18f
                c.drawLine(x, y, nx, y + h * 0.12f, p)
                x = nx; y += h * 0.12f
            }
        }
    }

    private fun drawMatrixRain(src: Bitmap, color: Int, time: Float) = overlay(src) { c, w, h ->
        val p = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }
        val cols = 18; val cw = w.toFloat() / cols
        for (k in 0 until cols) {
            val head = ((hash(k * 3.7f) + time * (0.3f + hash(k * 1.3f) * 0.4f)) % 1f) * h
            p.shader = LinearGradient(0f, head - h * 0.4f, 0f, head, Color.TRANSPARENT, color, Shader.TileMode.CLAMP)
            c.drawRect(k * cw + 2f, max(0f, head - h * 0.4f), (k + 1) * cw - 2f, head, p)
        }
    }

    private fun drawRadialStreaks(src: Bitmap, color: Int, time: Float) = overlay(src) { c, w, h ->
        val cx = w * 0.5f; val cy = h * 0.5f; val maxR = hypot(cx, cy)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; strokeWidth = 2.5f; alpha = 165
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }
        for (k in 0 until 24) {
            val a = k * (2f * PI.toFloat() / 24f) + hash(k * 2.7f) * 0.2f
            val r0 = maxR * (0.25f + hash(k * 5.1f + floor(time * 2f)) * 0.3f)
            c.drawLine(cx + cos(a) * r0, cy + sin(a) * r0, cx + cos(a) * maxR, cy + sin(a) * maxR, p)
        }
    }

    private fun drawStripes(src: Bitmap, color: Int, time: Float) = overlay(src) { c, w, h ->
        val p = Paint().apply {
            this.color = Color.argb(120, Color.red(color), Color.green(color), Color.blue(color))
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
        val step = max(10, min(w, h) / 10)
        val off = ((time * 24f) % step).toInt()
        var y = -step + off
        while (y < h) { c.drawRect(0f, y.toFloat(), w.toFloat(), (y + step / 2f), p); y += step }
    }

    private fun drawOverlayTint(src: Bitmap, color: Int, amount: Float) = overlay(src) { c, w, h ->
        val p = Paint().apply {
            this.color = Color.argb((amount.coerceIn(0f, 1f) * 190f).roundToInt(), Color.red(color), Color.green(color), Color.blue(color))
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
    }
}
