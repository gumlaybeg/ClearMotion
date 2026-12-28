package app.clearmotion.engine

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import app.clearmotion.fonts.FontLibrary
import app.clearmotion.model.DrawTool
import app.clearmotion.model.Layer
import app.clearmotion.model.MediaFillMode
import app.clearmotion.model.Scene
import app.clearmotion.model.blend
import app.clearmotion.model.borders
import app.clearmotion.model.content
import app.clearmotion.model.effects
import app.clearmotion.model.font
import app.clearmotion.model.gradient
import app.clearmotion.model.parseColor
import app.clearmotion.model.shadow
import app.clearmotion.model.stroke
import app.clearmotion.model.strokes
import app.clearmotion.model.textAlign
import app.clearmotion.model.textSize
import app.clearmotion.model.textSpacing
import app.clearmotion.model.wrapWidth
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal class SceneRenderer {
    @Volatile var scene: Scene? = null
    @Volatile var fonts: FontLibrary? = null
    val pictures = ConcurrentHashMap<String, Bitmap>()

    fun renderToCanvas(
        canvas: Canvas,
        timeMs: Double,
        scale: Float,
        dx: Float,
        dy: Float,
        viewportBg: Int,
        selectedId: Long,
        handles: Int,
        view: PreviewView?,
    ) {
        canvas.drawColor(viewportBg)
        val s = scene ?: return
        val w = s.width.toFloat().coerceAtLeast(1f)
        val h = s.height.toFloat().coerceAtLeast(1f)
        val fit = if (scale > 0f) scale else min(canvas.width / w, canvas.height / h) * 0.9f
        val left = if (scale > 0f) dx else (canvas.width - w * fit) * 0.5f
        val top = if (scale > 0f) dy else (canvas.height - h * fit) * 0.5f

        canvas.save()
        canvas.translate(left, top)
        canvas.scale(fit, fit)

        // Scene background
        val sceneBg = s.bgColor.let { if (it == 0) 0xFF000000.toInt() else it }
        if (Color.alpha(sceneBg) < 255) {
            drawCheckerboard(canvas, w, h, 32f)
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = sceneBg }
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // Clip scene bounds when rendering normally
        val clipSave = canvas.save()
        canvas.clipRect(0f, 0f, w, h)
        renderSceneLayers(canvas, s, timeMs, view?.solo ?: 0, view?.soloIds ?: emptyList(), view?.lowQuality == true)
        canvas.restoreToCount(clipSave)

        // Grid overlay
        val grid = view?.gridSpacing ?: 0f
        if (grid > 0f) {
            val gp = Paint().apply {
                color = 0x33FFFFFF
                strokeWidth = (1f / fit).coerceAtLeast(0.5f)
            }
            var x = grid
            while (x < w) {
                canvas.drawLine(x, 0f, x, h, gp)
                x += grid
            }
            var y = grid
            while (y < h) {
                canvas.drawLine(0f, y, w, y, gp)
                y += grid
            }
        }

        // Snap guides
        view?.guides?.forEach { g ->
            val gp = Paint().apply {
                color = 0xCC41F2B6.toInt()
                strokeWidth = (if (g.wide) 2.5f else 1.25f) / fit
            }
            if (g.vertical) canvas.drawLine(g.at, 0f, g.at, h, gp)
            else canvas.drawLine(0f, g.at, w, g.at, gp)
        }

        // Frame border
        val borderPaint = Paint().apply {
            style = Paint.Style.STROKE
            color = 0x33FFFFFF
            strokeWidth = (1.5f / fit).coerceAtLeast(0.5f)
        }
        canvas.drawRect(0f, 0f, w, h, borderPaint)

        // Selection box & handles
        if (selectedId != 0L && handles != -1) {
            val quad = layerQuad(selectedId, timeMs)
            if (quad != null && quad.size >= 8) {
                val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = 0x88000000.toInt()
                    strokeWidth = (2.8f / fit).coerceAtLeast(1.1f)
                }
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = Color.WHITE
                    strokeWidth = (1.6f / fit).coerceAtLeast(0.75f)
                }
                val outline = Path().apply {
                    moveTo(quad[0], quad[1])
                    lineTo(quad[2], quad[3])
                    lineTo(quad[4], quad[5])
                    lineTo(quad[6], quad[7])
                    close()
                }
                canvas.drawPath(outline, halo)
                canvas.drawPath(outline, p)
                if (handles >= 0) {
                    val hr = (5.5f / fit).coerceAtLeast(2.2f)
                    val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                    val dotBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        color = Color.BLACK
                        strokeWidth = (1.4f / fit).coerceAtLeast(0.6f)
                    }
                    val pts = List(4) { i -> quad[i * 2] to quad[i * 2 + 1] } + List(4) { i ->
                        val next = (i + 1) % 4
                        (quad[i * 2] + quad[next * 2]) * 0.5f to (quad[i * 2 + 1] + quad[next * 2 + 1]) * 0.5f
                    }
                    for ((px, py) in pts) {
                        canvas.drawCircle(px, py, hr, dotFill)
                        canvas.drawCircle(px, py, hr, dotBorder)
                    }
                }
            }
        }

        canvas.restore()
    }

    private fun drawCheckerboard(canvas: Canvas, w: Float, h: Float, cell: Float) {
        val light = Paint().apply { color = 0xFFCCCCCC.toInt() }
        val dark = Paint().apply { color = 0xFF999999.toInt() }
        canvas.drawRect(0f, 0f, w, h, light)
        var row = 0
        var y = 0f
        while (y < h) {
            var col = row % 2
            var x = col * cell
            while (x < w) {
                canvas.drawRect(x, y, min(x + cell, w), min(y + cell, h), dark)
                x += cell * 2f
                col += 2
            }
            y += cell
            row++
        }
    }

    private fun renderSceneLayers(
        canvas: Canvas,
        s: Scene,
        timeMs: Double,
        solo: Int,
        soloIds: List<Long>,
        lowQuality: Boolean = false,
    ) {
        val timeInt = timeMs.roundToInt()
        val soloSet = soloIds.toSet()
        for (rawLayer in s.layers) {
            if (rawLayer.kind == "camera" || rawLayer.kind == "audio" || rawLayer.kind == "nullobj") continue
            if (solo == 1 && soloSet.isNotEmpty() && rawLayer.id !in soloSet) continue
            if (!rawLayer.activeAt(timeInt)) continue
            val quantFx = rawLayer.effects.lastOrNull {
                it["hidden"] != "true" && SoftwareEffects.canonicalId(it["id"] ?: "") == "absent.timequant"
            }
            val effectiveTimeMs = if (quantFx != null) {
                val steps = SoftwareEffects.propFloat(quantFx, "stepsPerSecond", 0f, 5f).coerceIn(0.25f, 120f)
                val stepMs = 1000.0 / steps.toDouble()
                kotlin.math.floor(timeMs / stepMs) * stepMs
            } else {
                timeMs
            }
            val effTimeInt = effectiveTimeMs.roundToInt()
            val layer = rawLayer.at(effTimeInt, s.fps)
            renderLayer(canvas, s, layer, effectiveTimeMs, depth = 0, lowQuality = lowQuality)
        }
    }

    private fun renderLayer(canvas: Canvas, s: Scene, layer: Layer, timeMs: Double, depth: Int, lowQuality: Boolean = false) {
        if (depth > 8) return
        val opacity = layer.opacity.coerceIn(0f, 1f)
        if (opacity <= 0.001f) return

        val matrix = computeLayerMatrix(s, layer, timeMs)
        val hasRasterFx = layer.effects.any { it["hidden"] != "true" && isRasterEffect(it["id"] ?: "") }
        val bm = blendModeOf(layer.blend)

        val save = if (bm != null || opacity < 0.999f) {
            val lp = Paint().apply {
                alpha = (opacity * 255f).roundToInt().coerceIn(0, 255)
                if (bm != null) blendMode = bm
            }
            canvas.saveLayer(null, lp)
        } else {
            canvas.save()
        }

        if (hasRasterFx) {
            val bounds = localBounds(layer)
            val needsPad = layer.effects.any { it["hidden"] != "true" && effectNeedsPadding(it["id"] ?: "") }
            val pad = if (needsPad) 80f else 0f
            val rawW = (bounds.width() + pad * 2f).coerceAtLeast(16f)
            val rawH = (bounds.height() + pad * 2f).coerceAtLeast(16f)
            val maxLayerScale = max(abs(layer.scale[0]), abs(layer.scale[1])).coerceIn(1f, 4f)
            val maxSide = if (lowQuality) 1024 else 2048
            val renderScale = min(maxLayerScale, maxSide.toFloat() / max(rawW, rawH)).coerceAtLeast(0.1f)
            val bw = (rawW * renderScale).roundToInt().coerceIn(16, maxSide)
            val bh = (rawH * renderScale).roundToInt().coerceIn(16, maxSide)
            val off = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val offCanvas = Canvas(off)
            offCanvas.scale(renderScale, renderScale)
            offCanvas.translate(-bounds.left + pad, -bounds.top + pad)
            drawLayerLocal(offCanvas, s, layer, timeMs, depth)

            val deltaT = 16.0
            val prevL = layer.at((timeMs - deltaT).roundToInt(), s.fps)
            val nextL = layer.at((timeMs + deltaT).roundToInt(), s.fps)
            val vx = (nextL.location[0] - prevL.location[0]) * 15f
            val vy = (nextL.location[1] - prevL.location[1]) * 15f
            val av = (nextL.rotation - prevL.rotation) * 15f
            val sv = (nextL.scale[0] - prevL.scale[0]) * 15f

            val processed = SoftwareEffects.applyRasterEffects(off, layer.effects, layer, timeMs, vx, vy, av, sv)
            canvas.concat(matrix)
            val dst = RectF(bounds.left - pad, bounds.top - pad, bounds.right + pad, bounds.bottom + pad)
            canvas.drawBitmap(processed, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            if (processed !== off) processed.recycle()
            off.recycle()
        } else {
            canvas.concat(matrix)
            drawLayerLocal(canvas, s, layer, timeMs, depth)
        }

        canvas.restoreToCount(save)
    }

    private fun isRasterEffect(rawId: String): Boolean {
        val id = SoftwareEffects.canonicalId(rawId)
        return id !in NON_RASTER_EFFECTS
    }

    private fun effectNeedsPadding(rawId: String): Boolean {
        val id = SoftwareEffects.canonicalId(rawId)
        return id in EXPANDING_EFFECTS
    }

    private companion object {
        val NON_VISUAL_KINDS = setOf("camera", "audio", "nullobj")
        val NON_RASTER_EFFECTS = setOf(
            "absent.swing2",
            "absent.oscillate3",
            "absent.vshake",
            "absent.vshakenew",
            "absent.objectevo",
            "absent.timequant",
            "absent.textprogress",
            "absent.texttransform",
            "absent.textspacing",
        )
        val EXPANDING_EFFECTS = setOf(
            // Blurs & motion trails that bleed past layer edges
            "absent.blur", "absent.gaussianblur", "absent.gaussianblurplus",
            "absent.boxblur3", "absent.boxblurplus", "absent.directionalblur",
            "absent.motionblur", "absent.motionblur4", "absent.spinblur2",
            "absent.radialblur", "absent.zoomblur3", "absent.moblurplus",
            "absent.rgbmoblur", "absent.vortexblur", "absent.smoothchromatic",
            "absent.chromaticvortexblur", "absent.hexagonblur", "absent.lensblurobs",
            "absent.maskblur", "absent.streaks", "absent.streaksspin",
            "absent.streakszoom", "absent.starstreak", "absent.trails", "absent.newtrails",
            // Glows, shadows, outlines, rays, fringe
            "absent.glow", "absent.innerglow", "absent.softglow", "absent.lightglow",
            "absent.darkglow", "absent.deepglow2", "absent.edgeglow",
            "absent.longshadow2", "absent.longshadow2new", "absent.radialshadow2",
            "absent.rays", "absent.mattefringe", "absent.mattechoke", "absent.strokecolor",
            // Warps, repeats, chromatic shifts & glitches that displace pixels
            "absent.wavewarp", "absent.wavewarp2", "absent.bendwarp",
            "absent.pinchbulge2", "absent.bulge", "absent.twirl", "absent.swirl4",
            "absent.ripple", "absent.fractalwarp4", "absent.warpdist", "absent.refractionwarp",
            "absent.displacemap3", "absent.displacemaprad", "absent.noisedisplace",
            "absent.fake3d", "absent.repeat", "absent.scatter", "absent.grid", "absent.line", "absent.path",
            "absent.rgbsep", "absent.rgbsepnew", "absent.rgbsplit", "absent.chromabbr",
            "absent.glitch", "absent.crossglitch", "absent.glitchlines", "absent.glitchpixel",
            "absent.glitchrand", "absent.glitchscatter", "absent.glitchvhs", "absent.hardglitch",
            "absent.newoffsetglitch", "absent.rgbglitch", "absent.badsignal",
            "absent.vhsnoise", "absent.vhstape", "absent.tvanalogue", "absent.vcr",
            "absent.stretchsegment", "absent.pixelexplosion", "absent.meltings",
        )
    }

    private fun drawLayerLocal(canvas: Canvas, s: Scene, layer: Layer, timeMs: Double, depth: Int) {
        when (layer.kind) {
            "shape" -> drawShapeLayer(canvas, layer)
            "text" -> drawTextLayer(canvas, s, layer, timeMs)
            "drawing" -> drawDrawingLayer(canvas, layer)
            "embedScene" -> {
                val inner = layer.nested ?: return
                val localMs = (timeMs - layer.startTime).coerceAtLeast(0.0)
                canvas.save()
                canvas.translate(-inner.width * 0.5f, -inner.height * 0.5f)
                renderSceneLayers(canvas, inner, localMs, 0, emptyList())
                canvas.restore()
            }
        }
    }

    private fun drawShapeLayer(canvas: Canvas, layer: Layer) {
        val built = ShapeGeometry.build(layer)
        val path = built.path
        val bounds = built.bounds

        // Shadow
        val sh = layer.shadow
        if (sh.enabled && sh.opacity > 0f) {
            val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = sh.color
                alpha = (Color.alpha(sh.color) * sh.opacity).roundToInt().coerceIn(0, 255)
                if (sh.size > 0.5f) maskFilter = BlurMaskFilter(sh.size, BlurMaskFilter.Blur.NORMAL)
                style = if (layer.fillType != "none" && built.closed) Paint.Style.FILL else Paint.Style.STROKE
                strokeWidth = layer.stroke.width
            }
            canvas.save()
            canvas.translate(sh.x, sh.y)
            canvas.drawPath(path, sp)
            canvas.restore()
        }

        // Fill
        when (layer.fillType) {
            "color" -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = layer.fillColor
                }
                canvas.drawPath(path, p)
            }
            "gradient" -> {
                val g = layer.gradient
                val x0 = bounds.left + g.x0 * bounds.width()
                val y0 = bounds.top + g.y0 * bounds.height()
                val x1 = bounds.left + g.x1 * bounds.width()
                val y1 = bounds.top + g.y1 * bounds.height()
                val shader = when (g.type) {
                    "radial" -> {
                        val r = max(1f, Math.hypot((x1 - x0).toDouble(), (y1 - y0).toDouble()).toFloat())
                        RadialGradient(x0, y0, r, g.startColor, g.endColor, Shader.TileMode.CLAMP)
                    }
                    "sweep" -> SweepGradient(bounds.centerX(), bounds.centerY(), g.startColor, g.endColor)
                    else -> LinearGradient(x0, y0, x1, y1, g.startColor, g.endColor, Shader.TileMode.CLAMP)
                }
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    this.shader = shader
                }
                canvas.drawPath(path, p)
            }
            "media" -> {
                val fill = layer.mediaFill
                val bmp = fill?.let { pictures["${layer.id}:${it.uri}"] ?: pictures[it.uri] }
                if (bmp != null && !bmp.isRecycled) {
                    canvas.save()
                    canvas.clipPath(path)
                    val dst = computeMediaDstRect(bmp.width.toFloat(), bmp.height.toFloat(), bounds, fill.mode)
                    canvas.drawBitmap(bmp, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    canvas.restore()
                } else {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF333B48.toInt() }
                    canvas.drawPath(path, p)
                    val iconP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0x66FFFFFF
                        textAlign = Paint.Align.CENTER
                        textSize = min(bounds.width(), bounds.height()) * 0.2f
                    }
                    canvas.drawText("IMG", bounds.centerX(), bounds.centerY() + iconP.textSize * 0.35f, iconP)
                }
            }
        }

        // Stroke
        val st = layer.stroke
        if (st.enabled && st.width > 0f) {
            val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = st.color
                strokeWidth = st.width
                strokeCap = when (st.cap) {
                    "square" -> Paint.Cap.SQUARE
                    "butt" -> Paint.Cap.BUTT
                    else -> Paint.Cap.ROUND
                }
                strokeJoin = when (st.join) {
                    "round" -> Paint.Join.ROUND
                    "miter" -> Paint.Join.MITER
                    else -> Paint.Join.BEVEL
                }
            }
            canvas.drawPath(path, sp)
        }

        // Borders
        for (b in layer.borders) {
            if (!b.enabled || b.size <= 0f) continue
            val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = b.color
                strokeWidth = b.size
                strokeJoin = Paint.Join.ROUND
            }
            canvas.save()
            if (b.direction == "inside") {
                canvas.clipPath(path)
                bp.strokeWidth = b.size * 2f
            }
            canvas.drawPath(path, bp)
            canvas.restore()
        }
    }

    internal fun computeMediaDstRect(srcW: Float, srcH: Float, bounds: RectF, mode: MediaFillMode): RectF {
        if (mode == MediaFillMode.Stretch || srcW <= 0f || srcH <= 0f) return RectF(bounds)
        val scale = when (mode) {
            MediaFillMode.Fit -> min(bounds.width() / srcW, bounds.height() / srcH)
            else -> max(bounds.width() / srcW, bounds.height() / srcH)
        }
        val dw = srcW * scale
        val dh = srcH * scale
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        return RectF(cx - dw * 0.5f, cy - dh * 0.5f, cx + dw * 0.5f, cy + dh * 0.5f)
    }

    private fun drawTextLayer(canvas: Canvas, s: Scene, layer: Layer, timeMs: Double) {
        val rawText = layer.content
        val duration = (layer.endTime - layer.startTime).coerceAtLeast(1).toFloat()
        val text = SoftwareEffects.applyTextProgress(rawText, layer.effects, layer.t, timeMs, duration)
        if (text.isEmpty()) return

        val tf = runCatching { fonts?.typeface(layer.font) }.getOrNull() ?: Typeface.DEFAULT
        val sizePx = layer.textSize * 3f
        val letterSpace = layer.textSpacing("letterspacing", 0f)
        val lineSpaceMult = layer.textSpacing("linespacing", 1f).coerceIn(0.1f, 10f)
        val wrap = layer.wrapWidth.coerceAtLeast(16)
        val align = when (layer.textAlign) {
            "center" -> Layout.Alignment.ALIGN_CENTER
            "right" -> Layout.Alignment.ALIGN_OPPOSITE
            else -> Layout.Alignment.ALIGN_NORMAL
        }

        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizePx
            typeface = tf
            color = layer.fillColor
            letterSpacing = letterSpace
        }

        val sh = layer.shadow
        if (sh.enabled && sh.opacity > 0f) {
            val sc = Color.argb((Color.alpha(sh.color) * sh.opacity).roundToInt().coerceIn(0, 255), Color.red(sh.color), Color.green(sh.color), Color.blue(sh.color))
            paint.setShadowLayer(sh.size.coerceAtLeast(0.5f), sh.x, sh.y, sc)
        }

        val tt = SoftwareEffects.activeTextTransform(layer.effects, layer.t)
        if (tt != null) {
            drawTextWithTransform(canvas, text, paint, wrap, align, lineSpaceMult, tt, layer.borders)
            return
        }

        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, wrap)
            .setAlignment(align)
            .setLineSpacing(0f, lineSpaceMult)
            .setIncludePad(true)
            .build()

        canvas.save()
        canvas.translate(-wrap * 0.5f, -layout.height * 0.5f)
        // Draw borders behind fill
        for (b in layer.borders) {
            if (!b.enabled || b.size <= 0f) continue
            val bp = TextPaint(paint).apply {
                style = Paint.Style.STROKE
                strokeWidth = b.size * 2f
                strokeJoin = Paint.Join.ROUND
                color = b.color
                clearShadowLayer()
            }
            StaticLayout.Builder.obtain(text, 0, text.length, bp, wrap)
                .setAlignment(align)
                .setLineSpacing(0f, lineSpaceMult)
                .setIncludePad(true)
                .build()
                .draw(canvas)
        }
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawTextWithTransform(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        wrap: Int,
        align: Layout.Alignment,
        lineSpaceMult: Float,
        tt: SoftwareEffects.TextTransformParams,
        borders: List<app.clearmotion.model.Border>,
    ) {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, wrap)
            .setAlignment(align)
            .setLineSpacing(0f, lineSpaceMult)
            .setIncludePad(true)
            .build()
        val baseColor = paint.color
        val baseAlpha = Color.alpha(baseColor)

        val items = mutableListOf<Triple<String, Float, Float>>()
        for (lineIdx in 0 until layout.lineCount) {
            val lStart = layout.getLineStart(lineIdx)
            val lEnd = layout.getLineEnd(lineIdx)
            val lineStr = text.substring(lStart, lEnd).trimEnd('\n')
            val lineLeft = layout.getLineLeft(lineIdx)
            val baseline = layout.getLineBaseline(lineIdx).toFloat()
            when (tt.component) {
                3 -> items += Triple(lineStr, lineLeft, baseline)
                2 -> {
                    var cursor = 0
                    val regex = Regex("\\S+")
                    for (m in regex.findAll(lineStr)) {
                        val x = lineLeft + paint.measureText(lineStr, 0, m.range.first)
                        items += Triple(m.value, x, baseline)
                        cursor = m.range.last
                    }
                    if (cursor == 0 && lineStr.isNotEmpty()) items += Triple(lineStr, lineLeft, baseline)
                }
                else -> {
                    for (i in lineStr.indices) {
                        val x = lineLeft + paint.measureText(lineStr, 0, i)
                        items += Triple(lineStr[i].toString(), x, baseline)
                    }
                }
            }
        }

        canvas.save()
        canvas.translate(-wrap * 0.5f, -layout.height * 0.5f)
        items.forEachIndexed { idx, (str, x, baseline) ->
            val w = SoftwareEffects.textTransformWeight(idx, items.size, tt)
            val strW = paint.measureText(str)
            val cx = x + strW * 0.5f
            val cy = baseline - paint.textSize * 0.3f

            val drawPaint = TextPaint(paint)
            val col = if (tt.useFillColor && w > 0.01f) blendColors(baseColor, tt.fillColor, w) else baseColor
            val alphaMult = (1f + tt.alpha * w).coerceIn(0f, 1f)
            drawPaint.color = col
            drawPaint.alpha = (baseAlpha * alphaMult).roundToInt().coerceIn(0, 255)

            canvas.save()
            canvas.translate(tt.offsetX * w, -tt.offsetY * w)
            val pivX = if (tt.anchor == 1) cx else wrap * 0.5f
            val pivY = if (tt.anchor == 1) cy else layout.height * 0.5f
            canvas.translate(pivX, pivY)
            canvas.rotate(tt.angle * w)
            val sx = (1f + tt.scale * w + tt.stretch * w).coerceAtLeast(0.01f)
            val sy = (1f + tt.scale * w).coerceAtLeast(0.01f)
            canvas.scale(sx, sy)
            canvas.translate(-pivX, -pivY)

            for (b in borders) {
                if (!b.enabled || b.size <= 0f) continue
                val bp = TextPaint(drawPaint).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = b.size * 2f
                    color = b.color
                    clearShadowLayer()
                }
                canvas.drawText(str, x, baseline, bp)
            }
            canvas.drawText(str, x, baseline, drawPaint)
            canvas.restore()
        }
        canvas.restore()
    }

    private fun drawDrawingLayer(canvas: Canvas, layer: Layer) {
        val strokes = layer.strokes
        for (st in strokes) {
            if (st.points.isEmpty()) continue
            val path = Path()
            path.moveTo(st.points[0].x, st.points[0].y)
            for (i in 1 until st.points.size) {
                path.lineTo(st.points[i].x, st.points[i].y)
            }
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.color
                strokeWidth = st.width
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                style = if (st.tool == DrawTool.Fill) Paint.Style.FILL else Paint.Style.STROKE
                if (st.tool == DrawTool.Eraser) blendMode = BlendMode.CLEAR
            }
            if (st.tool == DrawTool.Fill) path.close()
            canvas.drawPath(path, p)
        }
    }

    private fun computeLayerMatrix(s: Scene, layer: Layer, timeMs: Double): Matrix {
        val m = Matrix()
        val parentId = layer.node["parent"]?.toLongOrNull() ?: 0L
        if (parentId != 0L) {
            val parent = s.layerAt(parentId, timeMs.roundToInt())
            if (parent != null) {
                m.set(computeLayerMatrix(s, parent, timeMs))
            }
        }
        val loc = layer.location
        val piv = layer.pivot
        val sc = layer.scale
        val rot = layer.rotation
        val sk = layer.skew
        val fx = SoftwareEffects.computeTransformDelta(layer.effects, layer.t, timeMs)
        val zScale = (1f + fx.dz / 1000f).coerceIn(0.05f, 10f)

        m.preTranslate(loc[0] + fx.dx, loc[1] + fx.dy)
        m.preRotate(rot + fx.dAngle)
        if (abs(sk[0]) > 0.01f || abs(sk[1]) > 0.01f) {
            m.preSkew(
                kotlin.math.tan(Math.toRadians(sk[0].toDouble())).toFloat(),
                kotlin.math.tan(Math.toRadians(sk[1].toDouble())).toFloat(),
            )
        }
        m.preScale(sc[0] * zScale, sc[1] * zScale)
        m.preTranslate(-piv[0], -piv[1])
        return m
    }

    private fun localBounds(layer: Layer): RectF = when (layer.kind) {
        "shape" -> ShapeGeometry.build(layer).bounds
        "text" -> {
            val wrap = layer.wrapWidth.coerceAtLeast(16).toFloat()
            val tf = runCatching { fonts?.typeface(layer.font) }.getOrNull() ?: Typeface.DEFAULT
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = layer.textSize * 3f
                typeface = tf
                letterSpacing = layer.textSpacing("letterspacing", 0f)
            }
            val txt = layer.content.ifEmpty { " " }
            val lay = StaticLayout.Builder.obtain(txt, 0, txt.length, tp, wrap.roundToInt())
                .setLineSpacing(0f, layer.textSpacing("linespacing", 1f).coerceIn(0.1f, 10f))
                .setIncludePad(true)
                .build()
            RectF(-wrap * 0.5f, -lay.height * 0.5f, wrap * 0.5f, lay.height * 0.5f)
        }
        "embedScene" -> {
            val inner = layer.nested
            val w = (inner?.width ?: 512).toFloat()
            val h = (inner?.height ?: 512).toFloat()
            RectF(-w * 0.5f, -h * 0.5f, w * 0.5f, h * 0.5f)
        }
        "drawing" -> {
            val b = RectF()
            var init = false
            for (st in layer.strokes) for (pt in st.points) {
                if (!init) { b.set(pt.x, pt.y, pt.x, pt.y); init = true }
                else b.union(pt.x, pt.y)
            }
            if (!init) RectF(-50f, -50f, 50f, 50f) else { b.inset(-20f, -20f); b }
        }
        else -> RectF(-50f, -50f, 50f, 50f)
    }

    fun layerBounds(layerId: Long, timeMs: Double): FloatArray? {
        val s = scene ?: return null
        val layer = s.layerAt(layerId, timeMs.roundToInt()) ?: return null
        if (layer.kind in NON_VISUAL_KINDS) return null
        val b = RectF(localBounds(layer))
        computeLayerMatrix(s, layer, timeMs).mapRect(b)
        return floatArrayOf(b.left, b.top, b.right, b.bottom)
    }

    fun layerQuad(layerId: Long, timeMs: Double): FloatArray? {
        val s = scene ?: return null
        val layer = s.layerAt(layerId, timeMs.roundToInt()) ?: return null
        if (layer.kind in NON_VISUAL_KINDS) return null
        val b = localBounds(layer)
        val pts = floatArrayOf(b.left, b.top, b.right, b.top, b.right, b.bottom, b.left, b.bottom)
        computeLayerMatrix(s, layer, timeMs).mapPoints(pts)
        return pts
    }

    fun layerOutline(layerId: Long, timeMs: Double): String? = null

    fun hitTest(x: Float, y: Float, timeMs: Double): Long {
        val s = scene ?: return 0L
        val tInt = timeMs.roundToInt()
        val inv = Matrix()
        val pt = floatArrayOf(x, y)
        for (raw in s.layers.asReversed()) {
            if (raw.kind in NON_VISUAL_KINDS) continue
            if (!raw.activeAt(tInt)) continue
            val layer = raw.at(tInt, s.fps)
            val m = computeLayerMatrix(s, layer, timeMs)
            if (!m.invert(inv)) continue
            pt[0] = x; pt[1] = y
            inv.mapPoints(pt)
            if (localBounds(layer).contains(pt[0], pt[1])) return layer.id
        }
        return 0L
    }

    fun still(timeMs: Double, width: Int, height: Int): ByteArray? {
        val s = scene ?: return null
        val w = width.coerceIn(1, 4096)
        val h = height.coerceIn(1, 4096)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val sx = w.toFloat() / s.width.coerceAtLeast(1)
        val sy = h.toFloat() / s.height.coerceAtLeast(1)
        renderToCanvas(c, timeMs, min(sx, sy), 0f, 0f, s.bgColor, 0L, -1, null)
        val buf = ByteBuffer.allocate(w * h * 4)
        bmp.copyPixelsToBuffer(buf)
        bmp.recycle()
        return buf.array()
    }

    fun shapeIcon(xml: String, size: Int, color: Int): ByteArray? {
        val sz = size.coerceIn(8, 512)
        val tempScene = runCatching { Scene.parse(xml) }.getOrNull() ?: return null
        val layer = tempScene.layers.firstOrNull() ?: return null
        val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val b = localBounds(layer)
        val bw = b.width().coerceAtLeast(1f)
        val bh = b.height().coerceAtLeast(1f)
        val fit = (sz * 0.72f) / max(bw, bh)
        c.save()
        c.translate(sz * 0.5f, sz * 0.5f)
        c.scale(fit, fit)
        c.translate(-b.centerX(), -b.centerY())
        val tinted = if (layer.kind == "shape" && layer.fillType == "color") layer.withFill("color", color) else layer
        drawLayerLocal(c, tempScene, tinted, 0.0, 0)
        c.restore()
        val buf = ByteBuffer.allocate(sz * sz * 4)
        bmp.copyPixelsToBuffer(buf)
        bmp.recycle()
        return buf.array()
    }

    private fun blendModeOf(id: String): BlendMode? = when (id) {
        "multiply" -> BlendMode.MULTIPLY
        "darken", "darker-color" -> BlendMode.DARKEN
        "color-burn", "linear-burn" -> BlendMode.COLOR_BURN
        "screen" -> BlendMode.SCREEN
        "lighten", "lighter-color" -> BlendMode.LIGHTEN
        "color-dodge", "linear-dodge" -> BlendMode.COLOR_DODGE
        "overlay", "soft-overlay" -> BlendMode.OVERLAY
        "soft-light" -> BlendMode.SOFT_LIGHT
        "hard-light", "vivid-light", "linear-light", "pin-light" -> BlendMode.HARD_LIGHT
        "diff" -> BlendMode.DIFFERENCE
        "exclusion" -> BlendMode.EXCLUSION
        "hue" -> BlendMode.HUE
        "saturation" -> BlendMode.SATURATION
        "color" -> BlendMode.COLOR
        "luminance" -> BlendMode.LUMINOSITY
        "mask" -> BlendMode.DST_IN
        "exclude" -> BlendMode.DST_OUT
        else -> null
    }

    private fun blendColors(c1: Int, c2: Int, t: Float): Int {
        val k = t.coerceIn(0f, 1f)
        val a = (Color.alpha(c1) + (Color.alpha(c2) - Color.alpha(c1)) * k).roundToInt()
        val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * k).roundToInt()
        val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * k).roundToInt()
        val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * k).roundToInt()
        return Color.argb(a, r, g, b)
    }
}
