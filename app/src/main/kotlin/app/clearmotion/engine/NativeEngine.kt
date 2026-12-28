package app.clearmotion.engine

import android.graphics.Bitmap
import android.hardware.HardwareBuffer
import android.view.Surface
import app.clearmotion.fonts.FontLibrary
import app.clearmotion.model.Scene
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

class NativeEngine(backend: Backend) : AutoCloseable {
    enum class Backend { GRAPHITE, GANESH }

    private var handle = if (nativeAvailable) nativeCreate(backend.ordinal) else 0L
    private val nextTargetId = AtomicLong(1L)
    private val fallbackSurfaces = ConcurrentHashMap<Long, Surface>()
    private val renderer = SceneRenderer()

    fun setFontLibrary(library: FontLibrary?) {
        renderer.fonts = library
    }

    val failed: Boolean get() = if (nativeAvailable) nativeFailed(handle) else false

    val info: String get() = if (nativeAvailable) nativeInfo(handle) else "android-canvas"

    fun attach(surface: Surface, forEncoder: Boolean): Long {
        if (nativeAvailable) {
            return nativeAttach(handle, surface, forEncoder).also { check(it != 0L) { "attach failed" } }
        }
        val id = nextTargetId.getAndIncrement()
        fallbackSurfaces[id] = surface
        return id
    }

    fun detach(target: Long) {
        if (nativeAvailable) {
            nativeDetach(handle, target)
        } else {
            fallbackSurfaces.remove(target)
        }
    }

    fun timing(target: Long): String = if (nativeAvailable) nativeTiming(handle, target) else "{}"

    fun setScene(xml: String) {
        if (nativeAvailable) {
            nativeSetScene(handle, xml.toByteArray())?.let { throw IllegalArgumentException(it) }
        } else {
            renderer.scene = runCatching { Scene.parse(xml) }.getOrNull()
        }
    }

    fun loadEffect(xml: String): String = if (nativeAvailable) nativeLoadEffect(handle, xml.toByteArray()) else "ok"

    val maxPictureSize: Int get() = if (nativeAvailable) nativeMaxPictureSize(handle) else 4096

    fun setPicture(uri: String, bitmap: Bitmap?, layerId: Long = 0): Boolean {
        if (nativeAvailable) {
            return nativeSetPicture(handle, uri.toByteArray(), layerId, bitmap, null, bitmap?.hasAlpha() == false)
        }
        val key = if (layerId != 0L) "$layerId:$uri" else uri
        if (bitmap == null) {
            renderer.pictures.remove(key)
        } else {
            if (bitmap.isRecycled) return false
            val usable = runCatching { bitmap.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return false
            renderer.pictures[key] = usable
        }
        return true
    }

    fun setPicture(uri: String, buffer: HardwareBuffer, layerId: Long = 0, opaque: Boolean = true): Boolean {
        if (nativeAvailable) {
            return nativeSetPicture(handle, uri.toByteArray(), layerId, null, buffer, opaque)
        }
        val key = if (layerId != 0L) "$layerId:$uri" else uri
        val wrapped = runCatching { Bitmap.wrapHardwareBuffer(buffer, null) }.getOrNull() ?: return false
        val copy = runCatching { wrapped.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
        wrapped.recycle()
        if (copy != null) {
            renderer.pictures[key] = copy
            return true
        }
        return false
    }

    fun renderScene(
        target: Long, timeMs: Double, scale: Float, dx: Float, dy: Float, background: Int, selectedId: Long, handles: Int,
        view: PreviewView,
    ): Int {
        if (nativeAvailable) {
            return nativeRenderScene(
                handle, target, timeMs, scale, dx, dy, background, selectedId, handles,
                view.pixels, if (view.lowQuality) 2 else 1, view.gridSpacing, view.solo, view.soloIds.takeIf { it.isNotEmpty() }?.toLongArray(),
                view.guides.flatMap { listOf(if (it.vertical) 1f else 0f, it.at, if (it.wide) 1f else 0f) }.toFloatArray(),
            )
        }
        return drawCanvas(target, timeMs, scale, dx, dy, background, selectedId, handles, view)
    }

    fun setCameraView(on: Boolean) {
        if (nativeAvailable) nativeSetCameraView(handle, on)
    }

    fun renderFrame(target: Long, timeMs: Double, background: Int, presentTimeNs: Long): Int {
        if (nativeAvailable) return nativeRenderFrame(handle, target, timeMs, background, presentTimeNs)
        return drawCanvas(target, timeMs, 0f, 0f, 0f, background, 0L, -1, null)
    }

    private fun drawCanvas(
        target: Long,
        timeMs: Double,
        scale: Float,
        dx: Float,
        dy: Float,
        background: Int,
        selectedId: Long,
        handles: Int,
        view: PreviewView?,
    ): Int {
        val surface = fallbackSurfaces[target] ?: return 0
        if (!surface.isValid) return 0
        return try {
            val canvas = surface.lockHardwareCanvas() ?: surface.lockCanvas(null) ?: return 0
            try {
                renderer.renderToCanvas(canvas, timeMs, scale, dx, dy, background, selectedId, handles, view)
            } finally {
                surface.unlockCanvasAndPost(canvas)
            }
            0
        } catch (_: Exception) {
            try {
                val canvas = surface.lockCanvas(null) ?: return 0
                try {
                    renderer.renderToCanvas(canvas, timeMs, scale, dx, dy, background, selectedId, handles, view)
                } finally {
                    surface.unlockCanvasAndPost(canvas)
                }
                0
            } catch (_: Exception) {
                0
            }
        }
    }

    fun layerQuad(layerId: Long, timeMs: Double): FloatArray? =
        if (nativeAvailable) nativeLayerQuad(handle, layerId, timeMs) else renderer.layerQuad(layerId, timeMs)

    fun layerBounds(layerId: Long, timeMs: Double): FloatArray? =
        if (nativeAvailable) nativeLayerBounds(handle, layerId, timeMs) else renderer.layerBounds(layerId, timeMs)

    fun layerOutline(layerId: Long, timeMs: Double): String? =
        if (nativeAvailable) nativeLayerOutline(handle, layerId, timeMs) else renderer.layerOutline(layerId, timeMs)

    fun hitTest(x: Float, y: Float, timeMs: Double): Long =
        if (nativeAvailable) nativeHitTest(handle, x, y, timeMs) else renderer.hitTest(x, y, timeMs)

    fun still(timeMs: Double, width: Int, height: Int): ByteArray? =
        if (nativeAvailable) nativeStill(handle, timeMs, width, height) else renderer.still(timeMs, width, height)

    fun shapeIcon(xml: String, size: Int, color: Int): ByteArray? =
        if (nativeAvailable) nativeShapeIcon(handle, xml.toByteArray(), size, color) else renderer.shapeIcon(xml, size, color)

    override fun close() {
        if (nativeAvailable && handle != 0L) {
            nativeDestroy(handle)
        }
        fallbackSurfaces.clear()
        renderer.pictures.clear()
        handle = 0
    }

    companion object {
        val nativeAvailable: Boolean = try {
            System.loadLibrary("amengine")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }

        fun ease(easing: String, us: FloatArray): FloatArray =
            if (nativeAvailable) nativeEase(easing, us) else FloatArray(us.size) { easeFallback(easing, us[it]) }

        fun ease(easing: String, u: Float): Float =
            if (easing.isEmpty()) u
            else if (nativeAvailable) nativeEase(easing, floatArrayOf(u))[0]
            else easeFallback(easing, u)

        private fun easeFallback(spec: String, rawU: Float): Float {
            val u0 = rawU.coerceIn(0f, 1f)
            if (spec.isBlank() || spec == "linear") return u0
            val parts = spec.trim().split(Regex("\\s+"))
            var idx = 0
            var reverse = false
            while (idx < parts.size && (parts[idx] == "local" || parts[idx] == "reverse")) {
                if (parts[idx] == "reverse") reverse = !reverse
                idx++
            }
            val u = if (reverse) 1f - u0 else u0
            val type = parts.getOrNull(idx) ?: return u0
            val p = parts.drop(idx + 1).mapNotNull { it.toFloatOrNull() }
            val result = when (type) {
                "linear" -> u
                "cubicBezier" -> if (p.size >= 4) cubicBezier(p[0], p[1], p[2], p[3], u) else u
                "bounce" -> {
                    val b = p.getOrNull(1)?.coerceIn(0f, 0.95f) ?: 0.8f
                    val freq = 1f + (1f - b) * 3f
                    1f - abs(cos(u * PI.toFloat() * freq * 1.5f)) * (1f - u).pow(1.5f)
                }
                "elastic" -> {
                    val half = (p.getOrNull(0) ?: 0.25f).coerceIn(0.02f, 0.98f)
                    val decay = (p.getOrNull(2) ?: 0.5f).coerceIn(0f, 1f)
                    val strength = (p.getOrNull(3) ?: 1f).coerceIn(0f, 1f)
                    if (u <= 0f) 0f else if (u >= 1f) 1f
                    else 1f + sin(u * PI.toFloat() / half) * strength * (1f - u).pow(1f + 4f * decay)
                }
                "step" -> {
                    val length = (p.getOrNull(0) ?: 0.25f).coerceIn(0.02f, 1f)
                    (u / length).toInt() * length
                }
                "cyclic" -> {
                    val period = (p.getOrNull(0) ?: 0.2857f).coerceIn(0.02f, 1f)
                    val phase = (u % period) / period
                    0.5f - 0.5f * cos(phase * 2f * PI.toFloat())
                }
                else -> u
            }
            return if (reverse) 1f - result else result
        }

        private fun cubicBezier(x1: Float, y1: Float, x2: Float, y2: Float, x: Float): Float {
            if (x <= 0f) return 0f
            if (x >= 1f) return 1f
            fun sample(a: Float, b: Float, t: Float): Float {
                val u = 1f - t
                return 3f * u * u * t * a + 3f * u * t * t * b + t * t * t
            }
            var lo = 0f
            var hi = 1f
            var t = x
            repeat(12) {
                t = (lo + hi) * 0.5f
                val cx = sample(x1, x2, t)
                if (cx < x) lo = t else hi = t
            }
            return sample(y1, y2, t)
        }

        @JvmStatic private external fun nativeCreate(backend: Int): Long
        @JvmStatic private external fun nativeDestroy(engine: Long)
        @JvmStatic private external fun nativeInfo(engine: Long): String
        @JvmStatic private external fun nativeFailed(engine: Long): Boolean
        @JvmStatic private external fun nativeAttach(engine: Long, surface: Surface, forEncoder: Boolean): Long
        @JvmStatic private external fun nativeDetach(engine: Long, target: Long)
        @JvmStatic private external fun nativeTiming(engine: Long, target: Long): String
        @JvmStatic private external fun nativeSetScene(engine: Long, xml: ByteArray): String?
        @JvmStatic private external fun nativeLoadEffect(engine: Long, xml: ByteArray): String
        @JvmStatic private external fun nativeMaxPictureSize(engine: Long): Int
        @JvmStatic private external fun nativeSetPicture(engine: Long, uri: ByteArray, layerId: Long,
                                                        bitmap: Bitmap?, buffer: HardwareBuffer?, opaque: Boolean): Boolean
        @JvmStatic private external fun nativeRenderScene(
            engine: Long, target: Long, timeMs: Double, scale: Float, dx: Float, dy: Float, background: Int,
            selectedId: Long, handles: Int, pixels: Boolean, pixelDivisor: Int, gridSpacing: Float, solo: Int, soloIds: LongArray?,
            guides: FloatArray,
        ): Int
        @JvmStatic private external fun nativeSetCameraView(engine: Long, on: Boolean)
        @JvmStatic private external fun nativeRenderFrame(
            engine: Long, target: Long, timeMs: Double, background: Int, presentTimeNs: Long,
        ): Int
        @JvmStatic private external fun nativeEase(easing: String, us: FloatArray): FloatArray
        @JvmStatic private external fun nativeLayerBounds(engine: Long, layerId: Long, timeMs: Double): FloatArray?
        @JvmStatic private external fun nativeLayerQuad(engine: Long, layerId: Long, timeMs: Double): FloatArray?
        @JvmStatic private external fun nativeLayerOutline(engine: Long, layerId: Long, timeMs: Double): String?
        @JvmStatic private external fun nativeHitTest(engine: Long, x: Float, y: Float, timeMs: Double): Long
        @JvmStatic private external fun nativeStill(engine: Long, timeMs: Double, width: Int, height: Int): ByteArray?
        @JvmStatic private external fun nativeShapeIcon(engine: Long, xml: ByteArray, size: Int, color: Int): ByteArray?
    }
}
