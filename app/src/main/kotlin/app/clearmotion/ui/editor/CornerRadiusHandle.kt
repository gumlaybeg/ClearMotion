package app.clearmotion.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.clearmotion.editor.EditorPanel
import app.clearmotion.editor.EditorState
import app.clearmotion.model.Layer
import kotlin.math.min

internal const val CORNER_RADIUS_HANDLE = 12

private val RoundedShapes = setOf(".roundrect", ".rect", ".callout.roundrect")

internal fun supportsCornerRadius(layer: Layer?): Boolean =
    layer != null && layer.shape in RoundedShapes

internal fun cornerRadiusOf(layer: Layer): Float {
    val default = if (layer.shape == ".rect") 0f else 25f
    val size = layer.prop("size")
    val w = size?.getOrNull(0) ?: 100f
    val h = size?.getOrNull(1) ?: 100f
    val raw = layer.prop("cornerRadius")?.getOrNull(0) ?: default
    return raw.coerceIn(0f, min(w, h))
}

private const val BASE_U = 0.12f
private const val MAX_U = 0.44f

internal fun cornerHandlePos(layer: Layer, q: List<Offset>): Offset {
    val size = layer.prop("size")
    val w = (size?.getOrNull(0) ?: 100f).coerceAtLeast(1f)
    val h = (size?.getOrNull(1) ?: 100f).coerceAtLeast(1f)
    val maxR = min(w, h).coerceAtLeast(1f)
    val frac = (cornerRadiusOf(layer) / maxR).coerceIn(0f, 1f)
    val u = BASE_U + frac * (MAX_U - BASE_U)
    return q[0] + (q[1] - q[0]) * u
}

internal fun cornerHandleHit(layer: Layer, q: List<Offset>, at: Offset, radius: Float): Boolean =
    supportsCornerRadius(layer) && (cornerHandlePos(layer, q) - at).getDistance() < radius

internal fun cornerRadiusFromPoint(layer: Layer, q: List<Offset>, at: Offset): Float {
    val size = layer.prop("size")
    val w = (size?.getOrNull(0) ?: 100f).coerceAtLeast(1f)
    val h = (size?.getOrNull(1) ?: 100f).coerceAtLeast(1f)
    val maxR = min(w, h).coerceAtLeast(1f)
    val edge = q[1] - q[0]
    val lenSq = edge.getDistanceSquared()
    if (lenSq < 1e-4f) return 0f
    val proj = ((at - q[0]).x * edge.x + (at - q[0]).y * edge.y) / lenSq
    val u = proj.coerceIn(BASE_U, MAX_U)
    val frac = (u - BASE_U) / (MAX_U - BASE_U)
    return (frac * maxR).coerceIn(0f, maxR)
}

private fun selectionOutlinePath(layer: Layer, q: List<Offset>): Path {
    val path = Path()
    val r = if (supportsCornerRadius(layer)) cornerRadiusOf(layer) else 0f
    if (r <= 0.5f) {
        path.moveTo(q[0].x, q[0].y)
        path.lineTo(q[1].x, q[1].y)
        path.lineTo(q[2].x, q[2].y)
        path.lineTo(q[3].x, q[3].y)
        path.close()
        return path
    }
    val size = layer.prop("size")
    val w = (size?.getOrNull(0) ?: 100f).coerceAtLeast(1f)
    val h = (size?.getOrNull(1) ?: 100f).coerceAtLeast(1f)
    val rx = (r / (2f * w)).coerceIn(0f, 0.5f)
    val ry = (r / (2f * h)).coerceIn(0f, 0.5f)
    val k = 0.55228475f

    fun lerp(a: Offset, b: Offset, t: Float) = a + (b - a) * t
    val p0in = lerp(q[0], q[3], ry)
    val p0out = lerp(q[0], q[1], rx)
    val p1in = lerp(q[1], q[0], rx)
    val p1out = lerp(q[1], q[2], ry)
    val p2in = lerp(q[2], q[1], ry)
    val p2out = lerp(q[2], q[3], rx)
    val p3in = lerp(q[3], q[2], rx)
    val p3out = lerp(q[3], q[0], ry)

    path.moveTo(p0in.x, p0in.y)
    var c1 = lerp(p0in, q[0], k)
    var c2 = lerp(p0out, q[0], k)
    path.cubicTo(c1.x, c1.y, c2.x, c2.y, p0out.x, p0out.y)
    path.lineTo(p1in.x, p1in.y)
    c1 = lerp(p1in, q[1], k)
    c2 = lerp(p1out, q[1], k)
    path.cubicTo(c1.x, c1.y, c2.x, c2.y, p1out.x, p1out.y)
    path.lineTo(p2in.x, p2in.y)
    c1 = lerp(p2in, q[2], k)
    c2 = lerp(p2out, q[2], k)
    path.cubicTo(c1.x, c1.y, c2.x, c2.y, p2out.x, p2out.y)
    path.lineTo(p3in.x, p3in.y)
    c1 = lerp(p3in, q[3], k)
    c2 = lerp(p3out, q[3], k)
    path.cubicTo(c1.x, c1.y, c2.x, c2.y, p3out.x, p3out.y)
    path.close()
    return path
}

@Composable
internal fun CornerRadiusHandle(
    state: EditorState,
    quad: FloatArray?,
    scale: Float,
    origin: Offset,
    visible: Boolean,
) {
    val layer = state.selected ?: return
    if (!visible || quad == null || quad.size < 8) return
    val q = List(4) { Offset(quad[2 * it], quad[2 * it + 1]) * scale + origin }
    val showCornerHandle = supportsCornerRadius(layer) &&
        (state.panel == EditorPanel.Tools || state.panel == EditorPanel.EditShape)
    val pos = if (showCornerHandle) cornerHandlePos(layer, q) else null
    val outline = selectionOutlinePath(layer, q)
    val center = (q[0] + q[2]) / 2f

    Canvas(Modifier.fillMaxSize()) {
        // Shape-hugging white selection outline with dark contrast halo
        val whiteStroke = 1.6.dp.toPx()
        val haloStroke = 2.8.dp.toPx()
        drawPath(outline, Color.Black.copy(alpha = 0.55f), style = Stroke(haloStroke))
        drawPath(outline, Color.White, style = Stroke(whiteStroke))

        // Subtle center pivot indicator
        val centerR = 1.8.dp.toPx()
        drawCircle(Color.White.copy(alpha = 0.7f), centerR, center)
        drawCircle(Color.Black.copy(alpha = 0.65f), centerR, center, style = Stroke(0.9.dp.toPx()))

        // 8 scale handles: 4 corners + 4 edge midpoints (white fill + crisp black border)
        val dotR = 5.5.dp.toPx()
        val dotStroke = 1.4.dp.toPx()
        val dots = q + List(4) { (q[it] + q[(it + 1) % 4]) / 2f }
        for (d in dots) {
            drawCircle(Color.White, dotR, d)
            drawCircle(Color.Black, dotR, d, style = Stroke(dotStroke))
        }

        // Compact white rounded-square || corner-radius handle on top edge
        if (pos != null) {
            val boxSize = 14.dp.toPx()
            val radius = CornerRadius(2.dp.toPx())
            val topLeft = Offset(pos.x - boxSize / 2f, pos.y - boxSize / 2f)
            drawRoundRect(Color.White, topLeft, Size(boxSize, boxSize), radius)
            drawRoundRect(Color.Black, topLeft, Size(boxSize, boxSize), radius, style = Stroke(1.3.dp.toPx()))
            val barOffset = 1.7.dp.toPx()
            val barHalfH = 3.1.dp.toPx()
            val barStroke = 1.35.dp.toPx()
            drawLine(
                Color.Black,
                Offset(pos.x - barOffset, pos.y - barHalfH),
                Offset(pos.x - barOffset, pos.y + barHalfH),
                barStroke,
                StrokeCap.Round,
            )
            drawLine(
                Color.Black,
                Offset(pos.x + barOffset, pos.y - barHalfH),
                Offset(pos.x + barOffset, pos.y + barHalfH),
                barStroke,
                StrokeCap.Round,
            )
        }
    }
}
