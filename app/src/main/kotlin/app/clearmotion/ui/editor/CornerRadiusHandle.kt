package app.clearmotion.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.clearmotion.editor.EditorPanel
import app.clearmotion.editor.EditorState
import app.clearmotion.model.Layer
import app.clearmotion.ui.theme.Am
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

private const val BASE_U = 0.08f

internal fun cornerHandlePos(layer: Layer, q: List<Offset>): Offset {
    val w = (layer.prop("size")?.getOrNull(0) ?: 100f).coerceAtLeast(1f)
    val r = cornerRadiusOf(layer)
    val frac = (r / (2f * w)).coerceIn(0f, 0.5f) / 0.5f
    val u = BASE_U + frac * (0.5f - BASE_U)
    return q[0] + (q[1] - q[0]) * u
}

internal fun cornerHandleHit(layer: Layer, q: List<Offset>, at: Offset, radius: Float): Boolean =
    supportsCornerRadius(layer) && (cornerHandlePos(layer, q) - at).getDistance() < radius

internal fun cornerRadiusFromPoint(layer: Layer, q: List<Offset>, at: Offset): Float {
    val size = layer.prop("size")
    val w = (size?.getOrNull(0) ?: 100f).coerceAtLeast(1f)
    val h = (size?.getOrNull(1) ?: 100f).coerceAtLeast(1f)
    val edge = q[1] - q[0]
    val lenSq = edge.getDistanceSquared()
    if (lenSq < 1e-4f) return 0f
    val proj = ((at - q[0]).x * edge.x + (at - q[0]).y * edge.y) / lenSq
    val u = proj.coerceIn(BASE_U, 0.5f)
    val frac = (u - BASE_U) / (0.5f - BASE_U)
    return (frac * w).coerceIn(0f, min(w, h))
}

@Composable
internal fun CornerRadiusHandle(state: EditorState, quad: FloatArray?, scale: Float, origin: Offset) {
    val layer = state.selected ?: return
    val showInTools = state.panel == EditorPanel.Tools && state.drawing == null
    if ((state.panel != EditorPanel.EditShape && !showInTools) || !supportsCornerRadius(layer) || quad == null) return
    val q = List(4) { Offset(quad[2 * it], quad[2 * it + 1]) * scale + origin }
    val pos = cornerHandlePos(layer, q)
    val accent = Am.Accent
    Canvas(Modifier.fillMaxSize()) {
        if (state.panel == EditorPanel.EditShape) {
            // Draw white bounding outline with subtle corner handles matching Edit Shape mode
            val outlineStroke = 1.5.dp.toPx()
            for (i in 0..3) {
                drawLine(Color.Black.copy(alpha = 0.45f), q[i], q[(i + 1) % 4], outlineStroke + 1.5.dp.toPx())
                drawLine(Color.White, q[i], q[(i + 1) % 4], outlineStroke)
            }
            val dotR = 5.5.dp.toPx()
            val dots = q + List(4) { (q[it] + q[(it + 1) % 4]) / 2f }
            for (d in dots) {
                drawCircle(Color.White, dotR, d)
                drawCircle(Color.Black, dotR, d, style = Stroke(1.2.dp.toPx()))
            }
        }
        // Highlighted green corner-radius pill handle with || grip bars
        val pw = 20.dp.toPx()
        val ph = 18.dp.toPx()
        val topLeft = Offset(pos.x - pw / 2f, pos.y - ph / 2f)
        drawRoundRect(accent, topLeft, Size(pw, ph), CornerRadius(3.dp.toPx()))
        drawRoundRect(Color.Black, topLeft, Size(pw, ph), CornerRadius(3.dp.toPx()), style = Stroke(1.4.dp.toPx()))
        val barOffset = 3.2.dp.toPx()
        val barHalfH = 4.2.dp.toPx()
        val barStroke = 2.dp.toPx()
        drawLine(Color(0xFF0A1F18), Offset(pos.x - barOffset, pos.y - barHalfH), Offset(pos.x - barOffset, pos.y + barHalfH), barStroke, StrokeCap.Round)
        drawLine(Color(0xFF0A1F18), Offset(pos.x + barOffset, pos.y - barHalfH), Offset(pos.x + barOffset, pos.y + barHalfH), barStroke, StrokeCap.Round)
    }
}
