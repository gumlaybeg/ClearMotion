package app.clearmotion.engine

import android.graphics.Path
import android.graphics.RectF
import app.clearmotion.model.Contour
import app.clearmotion.model.Layer
import app.clearmotion.model.contours
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

internal object ShapeGeometry {
    data class BuiltShape(val path: Path, val closed: Boolean, val bounds: RectF)

    fun build(layer: Layer): BuiltShape {
        val custom = layer.contours
        if (!custom.isNullOrEmpty()) {
            val path = contoursToPath(custom)
            val bounds = RectF()
            path.computeBounds(bounds, true)
            if (bounds.isEmpty) bounds.set(-50f, -50f, 50f, 50f)
            return BuiltShape(path, custom.any { it.closed }, bounds)
        }

        val shape = layer.shape
        val path = Path()
        var closed = true

        fun vec2(name: String, dx: Float, dy: Float): Pair<Float, Float> {
            val p = layer.prop(name)
            return (p?.getOrNull(0) ?: dx) to (p?.getOrNull(1) ?: dy)
        }

        fun scalar(name: String, d: Float): Float = layer.prop(name)?.getOrNull(0) ?: d
        fun boolProp(name: String, d: Boolean): Boolean =
            layer.propText(name)?.let { it == "true" || it == "1" } ?: d

        when (shape) {
            ".circle" -> {
                val (w, h) = vec2("size", 100f, 100f)
                path.addOval(RectF(-w, -h, w, h), Path.Direction.CW)
            }
            ".rect" -> {
                val (w, h) = vec2("size", 100f, 100f)
                val r = scalar("cornerRadius", 0f).coerceIn(0f, min(w, h))
                if (r > 0f) path.addRoundRect(RectF(-w, -h, w, h), r, r, Path.Direction.CW)
                else path.addRect(-w, -h, w, h, Path.Direction.CW)
            }
            ".roundrect" -> {
                val (w, h) = vec2("size", 100f, 100f)
                val r = scalar("cornerRadius", 25f).coerceIn(0f, min(w, h))
                path.addRoundRect(RectF(-w, -h, w, h), r, r, Path.Direction.CW)
            }
            ".plus" -> {
                val (w, h) = vec2("size", 100f, 100f)
                val stem = scalar("stemSize", 50f).coerceIn(0f, min(w, h) * 2f) * 0.5f
                path.moveTo(-stem, -h)
                path.lineTo(stem, -h)
                path.lineTo(stem, -stem)
                path.lineTo(w, -stem)
                path.lineTo(w, stem)
                path.lineTo(stem, stem)
                path.lineTo(stem, h)
                path.lineTo(-stem, h)
                path.lineTo(-stem, stem)
                path.lineTo(-w, stem)
                path.lineTo(-w, -stem)
                path.lineTo(-stem, -stem)
                path.close()
            }
            ".arc" -> {
                val start = scalar("startAngle", 0f)
                val end = scalar("endAngle", 90f)
                val r = scalar("radius", 100f).coerceAtLeast(1f)
                closed = boolProp("closed", false)
                path.addArc(RectF(-r, -r, r, r), start, end - start)
                if (closed) path.close()
            }
            ".pie" -> {
                val start = scalar("startAngle", 45f)
                val end = scalar("endAngle", 90f)
                val r = scalar("radius", 100f).coerceAtLeast(1f)
                path.moveTo(0f, 0f)
                path.arcTo(RectF(-r, -r, r, r), start, end - start, false)
                path.close()
            }
            ".triangle" -> {
                val p1 = vec2("p1", -100f, 100f)
                val p2 = vec2("p2", 0f, -100f)
                val p3 = vec2("p3", 100f, 100f)
                closed = boolProp("closed", true)
                path.moveTo(p1.first, p1.second)
                path.lineTo(p2.first, p2.second)
                path.lineTo(p3.first, p3.second)
                if (closed) path.close()
            }
            ".quad" -> {
                val p1 = vec2("p1", -100f, -100f)
                val p2 = vec2("p2", 50f, -100f)
                val p3 = vec2("p3", 100f, 100f)
                val p4 = vec2("p4", -100f, 100f)
                closed = boolProp("closed", true)
                path.moveTo(p1.first, p1.second)
                path.lineTo(p2.first, p2.second)
                path.lineTo(p3.first, p3.second)
                path.lineTo(p4.first, p4.second)
                if (closed) path.close()
            }
            ".penta" -> {
                val pts = listOf(
                    vec2("p1", -100f, -100f),
                    vec2("p2", 0f, -100f),
                    vec2("p3", 0f, 0f),
                    vec2("p4", 100f, 100f),
                    vec2("p5", -100f, 100f),
                )
                closed = boolProp("closed", true)
                path.moveTo(pts[0].first, pts[0].second)
                for (i in 1 until pts.size) path.lineTo(pts[i].first, pts[i].second)
                if (closed) path.close()
            }
            ".poly" -> {
                val sides = scalar("sideCount", 6f).toInt().coerceIn(3, 64)
                val r = scalar("radius", 100f).coerceAtLeast(1f)
                val offset = Math.toRadians(scalar("offsetAngle", 0f).toDouble() - 90.0)
                for (i in 0 until sides) {
                    val a = offset + i * (2.0 * PI / sides)
                    val x = (cos(a) * r).toFloat()
                    val y = (sin(a) * r).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
            ".star" -> {
                val count = scalar("pointCount", 5f).toInt().coerceIn(3, 64)
                val outer = scalar("outerRadius", 100f).coerceAtLeast(1f)
                val inner = scalar("innerRadius", 50f).coerceAtLeast(0.5f)
                val offset = Math.toRadians(scalar("offsetAngle", 0f).toDouble() - 90.0)
                for (i in 0 until count * 2) {
                    val r = if (i % 2 == 0) outer else inner
                    val a = offset + i * (PI / count)
                    val x = (cos(a) * r).toFloat()
                    val y = (sin(a) * r).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
            ".multifoil" -> {
                val count = scalar("pointCount", 5f).toInt().coerceIn(3, 64)
                val outer = scalar("outerRadius", 100f).coerceAtLeast(1f)
                val inner = scalar("innerRadius", 50f).coerceAtLeast(0.5f)
                val offset = Math.toRadians(scalar("offsetAngle", 0f).toDouble() - 90.0)
                val step = PI / count
                for (i in 0 until count) {
                    val a0 = offset + (2 * i - 1) * step
                    val ac = offset + (2 * i) * step
                    val a1 = offset + (2 * i + 1) * step
                    val x0 = (cos(a0) * inner).toFloat()
                    val y0 = (sin(a0) * inner).toFloat()
                    val cx = (cos(ac) * outer * 1.15f).toFloat()
                    val cy = (sin(ac) * outer * 1.15f).toFloat()
                    val x1 = (cos(a1) * inner).toFloat()
                    val y1 = (sin(a1) * inner).toFloat()
                    if (i == 0) path.moveTo(x0, y0)
                    path.quadTo(cx, cy, x1, y1)
                }
                path.close()
            }
            ".line" -> {
                val p1 = vec2("p1", -100f, 100f)
                val p2 = vec2("p2", 100f, -100f)
                closed = false
                path.moveTo(p1.first, p1.second)
                path.lineTo(p2.first, p2.second)
            }
            ".wideline" -> {
                val s = vec2("start", 0f, 0f)
                val e = vec2("end", 250f, -250f)
                val w = scalar("lineWidth", 40f).coerceAtLeast(1f) * 0.5f
                val dx = e.first - s.first
                val dy = e.second - s.second
                val len = hypot(dx, dy).coerceAtLeast(0.001f)
                val nx = -dy / len * w
                val ny = dx / len * w
                path.moveTo(s.first + nx, s.second + ny)
                path.lineTo(e.first + nx, e.second + ny)
                path.lineTo(e.first - nx, e.second - ny)
                path.lineTo(s.first - nx, s.second - ny)
                path.close()
            }
            ".arrow" -> {
                val s = vec2("start", 0f, 0f)
                val e = vec2("end", 250f, -250f)
                val lw = scalar("lineWidth", 40f).coerceAtLeast(1f) * 0.5f
                val hw = scalar("headWidth", 120f).coerceAtLeast(1f) * 0.5f
                val hl = scalar("headLength", 130f).coerceAtLeast(1f)
                val dx = e.first - s.first
                val dy = e.second - s.second
                val len = hypot(dx, dy).coerceAtLeast(0.001f)
                val ux = dx / len
                val uy = dy / len
                val nx = -uy
                val ny = ux
                val actualHl = min(hl, len)
                val bx = e.first - ux * actualHl
                val by = e.second - uy * actualHl
                path.moveTo(s.first + nx * lw, s.second + ny * lw)
                path.lineTo(bx + nx * lw, by + ny * lw)
                path.lineTo(bx + nx * hw, by + ny * hw)
                path.lineTo(e.first, e.second)
                path.lineTo(bx - nx * hw, by - ny * hw)
                path.lineTo(bx - nx * lw, by - ny * lw)
                path.lineTo(s.first - nx * lw, s.second - ny * lw)
                path.close()
            }
            ".callout.roundrect" -> {
                val (w, h) = vec2("size", 100f, 100f)
                val tail = vec2("tail", -50f, 150f)
                val r = scalar("cornerRadius", 25f).coerceIn(0f, min(w, h))
                val tw = scalar("tailWidth", 40f).coerceIn(2f, w * 2f) * 0.5f
                path.addRoundRect(RectF(-w, -h, w, h), r, r, Path.Direction.CW)
                val tx = tail.first.coerceIn(-w + tw, w - tw)
                val tailPath = Path().apply {
                    moveTo(tx - tw, h - 2f)
                    lineTo(tail.first, tail.second)
                    lineTo(tx + tw, h - 2f)
                    close()
                }
                path.op(tailPath, Path.Op.UNION)
            }
            ".moon" -> {
                val r = scalar("radius", 100f).coerceAtLeast(1f)
                val offset = scalar("offset", 250f) * 0.28f
                val main = Path().apply { addCircle(0f, 0f, r, Path.Direction.CW) }
                val cut = Path().apply { addCircle(offset, -offset * 0.35f, r * 0.85f, Path.Direction.CW) }
                path.set(main)
                path.op(cut, Path.Op.DIFFERENCE)
            }
            ".stamp" -> {
                val (w, h) = vec2("size", 150f, 150f)
                val r = scalar("cornerRadius", 5f).coerceIn(0f, min(w, h))
                val perf = (scalar("perforationSize", 40f) * 0.45f).coerceAtLeast(4f)
                val step = (perf * 2f + scalar("perforationSpacing", 20f)).coerceAtLeast(perf * 2.1f)
                path.addRoundRect(RectF(-w, -h, w, h), r, r, Path.Direction.CW)
                val holes = Path()
                var x = -w + step * 0.5f
                while (x < w) {
                    holes.addCircle(x, -h, perf * 0.5f, Path.Direction.CW)
                    holes.addCircle(x, h, perf * 0.5f, Path.Direction.CW)
                    x += step
                }
                var y = -h + step * 0.5f
                while (y < h) {
                    holes.addCircle(-w, y, perf * 0.5f, Path.Direction.CW)
                    holes.addCircle(w, y, perf * 0.5f, Path.Direction.CW)
                    y += step
                }
                path.op(holes, Path.Op.DIFFERENCE)
            }
            ".teardrop" -> {
                val r = scalar("radius", 100f).coerceAtLeast(1f)
                val tail = scalar("tail", 200f).coerceAtLeast(r)
                val squeeze = scalar("squeeze", 2.5f).coerceAtLeast(0.5f)
                path.moveTo(0f, -tail)
                path.cubicTo(r / squeeze, -tail * 0.4f, r, -r * 0.3f, r, r * 0.1f)
                path.arcTo(RectF(-r, -r + r * 0.1f, r, r + r * 0.1f), 0f, 180f, false)
                path.cubicTo(-r, -r * 0.3f, -r / squeeze, -tail * 0.4f, 0f, -tail)
                path.close()
            }
            else -> {
                val (w, h) = vec2("size", 100f, 100f)
                path.addRect(-w, -h, w, h, Path.Direction.CW)
            }
        }

        val bounds = RectF()
        path.computeBounds(bounds, true)
        if (bounds.width() < 1f && bounds.height() < 1f) {
            bounds.set(-10f, -10f, 10f, 10f)
        } else if (bounds.width() < 1f) {
            bounds.inset(-4f, 0f)
        } else if (bounds.height() < 1f) {
            bounds.inset(0f, -4f)
        }
        return BuiltShape(path, closed, bounds)
    }

    private fun contoursToPath(contours: List<Contour>): Path {
        val path = Path()
        for (c in contours) {
            if (c.knots.isEmpty()) continue
            val sub = Path()
            sub.moveTo(c.knots[0].p.x, c.knots[0].p.y)
            val segs = if (c.closed) c.knots.size else c.knots.size - 1
            for (i in 0 until segs) {
                val a = c.knots[i]
                val b = c.knots[(i + 1) % c.knots.size]
                if (a.outHandle == null && b.inHandle == null) {
                    sub.lineTo(b.p.x, b.p.y)
                } else {
                    val c1 = a.outHandle ?: a.p
                    val c2 = b.inHandle ?: b.p
                    sub.cubicTo(c1.x, c1.y, c2.x, c2.y, b.p.x, b.p.y)
                }
            }
            if (c.closed) sub.close()
            if (c.exclude && c.closed) {
                path.op(sub, Path.Op.DIFFERENCE)
            } else {
                path.addPath(sub)
            }
        }
        return path
    }
}
