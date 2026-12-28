package app.clearmotion.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.HardwareBuffer
import android.media.Image
import android.media.ImageReader
import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import app.clearmotion.engine.NativeEngine
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

internal sealed interface DecodedVideoFrame : Closeable {
    class Buffer(val image: Image) : DecodedVideoFrame {
        val hardwareBuffer: HardwareBuffer? get() = image.hardwareBuffer
        override fun close() = Unit
    }

    class Raster(val bitmap: Bitmap) : DecodedVideoFrame {
        override fun close() = Unit
    }
}

internal class VideoDecoder(
    private val context: Context,
    private val uri: String,
    private val maxBitmapSide: Int = 2048,
) : Closeable {
    private val extractor = MediaExtractor()
    private var codec: MediaCodec? = null
    private var reader: ImageReader? = null
    private var glGrabber: GlFrameGrabber? = null
    private var yuvReader: ImageReader? = null
    private var retriever: MediaMetadataRetriever? = null
    private var imageThread: HandlerThread? = null
    private val images = LinkedBlockingQueue<Image>()
    private val info = MediaCodec.BufferInfo()
    private var inputEnded = false
    private var outputEnded = false
    private var currentImage: Image? = null
    private var currentBitmap: Bitmap? = null
    private var currentPts = Long.MIN_VALUE
    private var positioned = false
    private var useHardwareBuffer = NativeEngine.nativeAvailable
    private var sourceWidth = 0
    private var sourceHeight = 0

    var timestamps: LongArray
        private set

    init {
        try {
            extractor.setDataSource(context, Uri.parse(uri), null)
            val track = (0 until extractor.trackCount).first {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            }
            val format = extractor.getTrackFormat(track)
            extractor.selectTrack(track)
            timestamps = VideoSources.timestamps(context, uri)
            extractor.seekTo(0, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            sourceWidth = format.getInteger(MediaFormat.KEY_WIDTH).coerceAtLeast(1)
            sourceHeight = format.getInteger(MediaFormat.KEY_HEIGHT).coerceAtLeast(1)
            format.setInteger(MediaFormat.KEY_ROTATION, 0)

            val outputSurface: Surface? = if (useHardwareBuffer) {
                imageThread = HandlerThread("am-video-images").apply { start() }
                reader = ImageReader.newInstance(
                    sourceWidth,
                    sourceHeight,
                    ImageFormat.PRIVATE,
                    4,
                    HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE,
                ).apply {
                    setOnImageAvailableListener({ source -> source.acquireNextImage()?.let { images.offer(it) } }, Handler(imageThread!!.looper))
                }
                reader!!.surface
            } else {
                val gl = runCatching { GlFrameGrabber(sourceWidth, sourceHeight, maxBitmapSide) }.getOrNull()
                if (gl != null) {
                    glGrabber = gl
                    gl.surface
                } else {
                    imageThread = HandlerThread("am-video-yuv").apply { start() }
                    val r = runCatching {
                        ImageReader.newInstance(sourceWidth, sourceHeight, ImageFormat.YUV_420_888, 3).apply {
                            setOnImageAvailableListener({ source -> source.acquireNextImage()?.let { images.offer(it) } }, Handler(imageThread!!.looper))
                        }
                    }.getOrNull()
                    yuvReader = r
                    r?.surface
                }
            }

            if (outputSurface != null) {
                codec = MediaCodec.createByCodecName(MediaCodecList(MediaCodecList.REGULAR_CODECS).findDecoderForFormat(format))
                codec!!.configure(format, outputSurface, null, 0)
                codec!!.start()
            } else {
                retriever = MediaMetadataRetriever().apply { setDataSource(context, Uri.parse(uri)) }
            }
        } catch (e: Exception) {
            close()
            throw e
        }
    }

    fun wantedPts(timeUs: Long): Long = timestamps.ptsAt(timeUs)

    fun frame(timeUs: Long, obsolete: () -> Boolean): DecodedVideoFrame? {
        val wanted = wantedPts(timeUs)
        if (wanted == currentPts) {
            currentImage?.let { return DecodedVideoFrame.Buffer(it) }
            currentBitmap?.takeIf { !it.isRecycled }?.let { return DecodedVideoFrame.Raster(it) }
        }
        val decoder = codec
        if (decoder == null) {
            val bmp = retrieveBitmapFallback(wanted) ?: return null
            currentBitmap?.recycle()
            currentBitmap = bmp
            currentPts = wanted
            return DecodedVideoFrame.Raster(bmp)
        }
        if (!positioned || wanted < currentPts || wanted - currentPts > 1_000_000 || outputEnded) {
            decoder.flush()
            drainImages()
            glGrabber?.drainPending()
            extractor.seekTo(wanted, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            inputEnded = false
            outputEnded = false
            positioned = true
        }
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (!outputEnded && !obsolete()) {
            check(System.nanoTime() < deadline) { "Decoder timed out at $wanted for $uri" }
            if (!inputEnded) {
                val index = decoder.dequeueInputBuffer(0)
                if (index >= 0) {
                    val size = extractor.readSampleData(decoder.getInputBuffer(index)!!, 0)
                    if (size < 0) {
                        decoder.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputEnded = true
                    } else {
                        decoder.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }
            val index = decoder.dequeueOutputBuffer(info, 5_000)
            if (index < 0) continue
            outputEnded = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
            val hasFrame = info.size > 0
            val pts = info.presentationTimeUs
            val show = hasFrame && (pts == wanted || abs(pts - wanted) <= 1_000L)
            if (useHardwareBuffer) {
                decoder.releaseOutputBuffer(index, show)
                if (show) {
                    val image = images.poll(2, TimeUnit.SECONDS) ?: error("Video frame did not reach ImageReader")
                    currentImage?.close()
                    currentImage = image
                    currentPts = pts
                    return DecodedVideoFrame.Buffer(image)
                }
            } else {
                val gl = glGrabber
                if (gl != null) {
                    if (show) gl.prepareWait()
                    decoder.releaseOutputBuffer(index, show)
                    if (show) {
                        val bmp = gl.awaitAndReadBitmap()
                        if (bmp != null) {
                            currentBitmap?.recycle()
                            currentBitmap = bmp
                            currentPts = pts
                            return DecodedVideoFrame.Raster(bmp)
                        }
                    }
                } else {
                    decoder.releaseOutputBuffer(index, show)
                    if (show) {
                        val image = images.poll(2, TimeUnit.SECONDS) ?: error("Video frame did not reach YUV ImageReader")
                        val bmp = image.use { yuv420ToBitmap(it, maxBitmapSide) }
                        if (bmp != null) {
                            currentBitmap?.recycle()
                            currentBitmap = bmp
                            currentPts = pts
                            return DecodedVideoFrame.Raster(bmp)
                        }
                    }
                }
            }
            if (hasFrame && pts > wanted + 1_000L) {
                val fallback = retrieveBitmapFallback(wanted)
                if (fallback != null && !useHardwareBuffer) {
                    currentBitmap?.recycle()
                    currentBitmap = fallback
                    currentPts = wanted
                    return DecodedVideoFrame.Raster(fallback)
                }
                error("Decoder skipped requested PTS $wanted")
            }
        }
        if (obsolete()) {
            positioned = false
            return null
        }
        val fallback = retrieveBitmapFallback(wanted)
        if (fallback != null && !useHardwareBuffer) {
            currentBitmap?.recycle()
            currentBitmap = fallback
            currentPts = wanted
            return DecodedVideoFrame.Raster(fallback)
        }
        error("Decoder ended before requested PTS $wanted")
    }

    private fun retrieveBitmapFallback(wantedUs: Long): Bitmap? {
        val mmr = retriever ?: MediaMetadataRetriever().also {
            runCatching { it.setDataSource(context, Uri.parse(uri)) }
            retriever = it
        }
        val raw = runCatching {
            mmr.getFrameAtTime(wantedUs, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: mmr.getFrameAtTime(wantedUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: mmr.frameAtTime
        }.getOrNull() ?: return null
        val argb = if (raw.config == Bitmap.Config.ARGB_8888) raw else {
            runCatching { raw.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()?.also { raw.recycle() } ?: raw
        }
        val longSide = max(argb.width, argb.height)
        return if (longSide <= maxBitmapSide) argb else {
            val scale = maxBitmapSide.toFloat() / longSide
            Bitmap.createScaledBitmap(
                argb,
                (argb.width * scale).roundToInt().coerceAtLeast(1),
                (argb.height * scale).roundToInt().coerceAtLeast(1),
                true,
            ).also { if (it !== argb) argb.recycle() }
        }
    }

    private fun drainImages() {
        generateSequence { images.poll() }.forEach { it.close() }
    }

    override fun close() {
        currentImage?.close(); currentImage = null
        currentBitmap?.recycle(); currentBitmap = null
        runCatching { codec?.stop() }; runCatching { codec?.release() }; codec = null
        reader?.setOnImageAvailableListener(null, null)
        reader?.close(); reader = null
        yuvReader?.setOnImageAvailableListener(null, null)
        yuvReader?.close(); yuvReader = null
        glGrabber?.close(); glGrabber = null
        imageThread?.quitSafely(); imageThread = null
        runCatching { retriever?.release() }; retriever = null
        drainImages()
        extractor.release()
    }
}

private class GlFrameGrabber(
    srcWidth: Int,
    srcHeight: Int,
    maxSide: Int,
) : Closeable {
    private val outW: Int
    private val outH: Int
    private val callbackThread = HandlerThread("am-video-gl-cb").apply { start() }
    private val callbackHandler = Handler(callbackThread.looper)

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var oesTexture = 0
    private var fboTexture = 0
    private var fbo = 0
    private var program = 0
    private var aPosLoc = 0
    private var aTexLoc = 0
    private var uTexMatLoc = 0
    private var uTexLoc = 0
    private val surfaceTexture: SurfaceTexture
    val surface: Surface
    private val quadVertices: FloatBuffer
    private val texMatrix = FloatArray(16)
    private val pixelBuffer: ByteBuffer

    @Volatile private var frameLatch: CountDownLatch? = null
    private val frameLock = Object()
    private var frameArrived = false

    init {
        val longSide = max(srcWidth, srcHeight).coerceAtLeast(1)
        val scale = if (longSide > maxSide) maxSide.toFloat() / longSide else 1f
        outW = (srcWidth * scale).roundToInt().coerceAtLeast(1)
        outH = (srcHeight * scale).roundToInt().coerceAtLeast(1)
        pixelBuffer = ByteBuffer.allocateDirect(outW * outH * 4).order(ByteOrder.nativeOrder())

        quadVertices = ByteBuffer.allocateDirect(QUAD_DATA.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(QUAD_DATA)
            position(0)
        }

        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(eglDisplay != EGL14.EGL_NO_DISPLAY) { "eglGetDisplay failed" }
        val version = IntArray(2)
        check(EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) { "eglInitialize failed" }

        val configAttribs = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        if (!EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] == 0) {
            val es2Attribs = configAttribs.copyOf().also { it[1] = EGL14.EGL_OPENGL_ES2_BIT }
            check(EGL14.eglChooseConfig(eglDisplay, es2Attribs, 0, configs, 0, 1, numConfigs, 0) && numConfigs[0] > 0) {
                "eglChooseConfig failed"
            }
        }
        val config = configs[0]!!
        eglContext = EGL14.eglCreateContext(
            eglDisplay,
            config,
            EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE),
            0,
        )
        check(eglContext != EGL14.EGL_NO_CONTEXT) { "eglCreateContext failed" }

        eglSurface = EGL14.eglCreatePbufferSurface(
            eglDisplay,
            config,
            intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE),
            0,
        )
        check(eglSurface != EGL14.EGL_NO_SURFACE) { "eglCreatePbufferSurface failed" }
        check(EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) { "eglMakeCurrent failed" }

        val texIds = IntArray(2)
        GLES20.glGenTextures(2, texIds, 0)
        oesTexture = texIds[0]
        fboTexture = texIds[1]

        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexture)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, fboTexture)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, outW, outH, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

        val fbos = IntArray(1)
        GLES20.glGenFramebuffers(1, fbos, 0)
        fbo = fbos[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, fboTexture, 0)
        check(GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE) { "Incomplete FBO" }

        program = createProgram(VERT_SHADER, FRAG_SHADER)
        aPosLoc = GLES20.glGetAttribLocation(program, "aPos")
        aTexLoc = GLES20.glGetAttribLocation(program, "aTex")
        uTexMatLoc = GLES20.glGetUniformLocation(program, "uTexMatrix")
        uTexLoc = GLES20.glGetUniformLocation(program, "uTexture")

        surfaceTexture = SurfaceTexture(oesTexture).apply {
            setDefaultBufferSize(srcWidth, srcHeight)
            setOnFrameAvailableListener({
                synchronized(frameLock) {
                    frameArrived = true
                    frameLatch?.countDown()
                    frameLock.notifyAll()
                }
            }, callbackHandler)
        }
        surface = Surface(surfaceTexture)
    }

    fun drainPending() {
        synchronized(frameLock) {
            frameArrived = false
            frameLatch = null
        }
    }

    fun prepareWait() {
        synchronized(frameLock) {
            frameArrived = false
            frameLatch = CountDownLatch(1)
        }
    }

    fun awaitAndReadBitmap(): Bitmap? {
        val latch = synchronized(frameLock) {
            if (frameArrived) null else frameLatch
        }
        if (latch != null && !latch.await(2, TimeUnit.SECONDS)) {
            return null
        }
        synchronized(frameLock) {
            frameArrived = false
            frameLatch = null
        }
        EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
        surfaceTexture.updateTexImage()
        surfaceTexture.getTransformMatrix(texMatrix)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo)
        GLES20.glViewport(0, 0, outW, outH)
        GLES20.glUseProgram(program)

        quadVertices.position(0)
        GLES20.glVertexAttribPointer(aPosLoc, 2, GLES20.GL_FLOAT, false, 16, quadVertices)
        GLES20.glEnableVertexAttribArray(aPosLoc)

        quadVertices.position(2)
        GLES20.glVertexAttribPointer(aTexLoc, 2, GLES20.GL_FLOAT, false, 16, quadVertices)
        GLES20.glEnableVertexAttribArray(aTexLoc)

        GLES20.glUniformMatrix4fv(uTexMatLoc, 1, false, texMatrix, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexture)
        GLES20.glUniform1i(uTexLoc, 0)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glFinish()

        pixelBuffer.position(0)
        GLES20.glReadPixels(0, 0, outW, outH, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixelBuffer)
        pixelBuffer.position(0)

        return Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888).apply {
            copyPixelsFromBuffer(pixelBuffer)
        }
    }

    override fun close() {
        runCatching {
            surfaceTexture.setOnFrameAvailableListener(null)
            surface.release()
            surfaceTexture.release()
        }
        runCatching {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY && eglContext != EGL14.EGL_NO_CONTEXT) {
                EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
                if (program != 0) GLES20.glDeleteProgram(program)
                if (fbo != 0) GLES20.glDeleteFramebuffers(1, intArrayOf(fbo), 0)
                val texs = intArrayOf(oesTexture, fboTexture).filter { it != 0 }.toIntArray()
                if (texs.isNotEmpty()) GLES20.glDeleteTextures(texs.size, texs, 0)
                EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            }
            if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
            if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) EGL14.eglTerminate(eglDisplay)
        }
        callbackThread.quitSafely()
    }

    private fun createProgram(vert: String, frag: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vert)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, frag)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        check(status[0] == GLES20.GL_TRUE) { "Program link failed: ${GLES20.glGetProgramInfoLog(prog)}" }
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        check(status[0] == GLES20.GL_TRUE) { "Shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}" }
        return shader
    }

    private companion object {
        // Flip output Y in FBO so glReadPixels (bottom-to-top) produces top-to-bottom Bitmap rows directly.
        val QUAD_DATA = floatArrayOf(
            -1f, -1f, 0f, 0f,
             1f, -1f, 1f, 0f,
            -1f,  1f, 0f, 1f,
             1f,  1f, 1f, 1f,
        )

        const val VERT_SHADER = """
            attribute vec2 aPos;
            attribute vec2 aTex;
            uniform mat4 uTexMatrix;
            varying vec2 vTex;
            void main() {
                gl_Position = vec4(aPos.x, -aPos.y, 0.0, 1.0);
                vTex = (uTexMatrix * vec4(aTex, 0.0, 1.0)).xy;
            }
        """

        const val FRAG_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            uniform samplerExternalOES uTexture;
            varying vec2 vTex;
            void main() {
                gl_FragColor = texture2D(uTexture, vTex);
            }
        """
    }
}

private fun yuv420ToBitmap(image: Image, maxSide: Int): Bitmap? {
    val w = image.width
    val h = image.height
    if (w <= 0 || h <= 0 || image.planes.size < 3) return null
    val yPlane = image.planes[0]
    val uPlane = image.planes[1]
    val vPlane = image.planes[2]
    val yBuf = yPlane.buffer
    val uBuf = uPlane.buffer
    val vBuf = vPlane.buffer
    val yRowStride = yPlane.rowStride
    val yPixStride = yPlane.pixelStride
    val uRowStride = uPlane.rowStride
    val uPixStride = uPlane.pixelStride
    val vRowStride = vPlane.rowStride
    val vPixStride = vPlane.pixelStride

    val longSide = max(w, h)
    val step = if (longSide > maxSide) kotlin.math.ceil(longSide.toDouble() / maxSide).toInt().coerceAtLeast(1) else 1
    val outW = (w / step).coerceAtLeast(1)
    val outH = (h / step).coerceAtLeast(1)
    val pixels = IntArray(outW * outH)

    for (oy in 0 until outH) {
        val y = oy * step
        val uvY = y shr 1
        val yRow = y * yRowStride
        val uRow = uvY * uRowStride
        val vRow = uvY * vRowStride
        for (ox in 0 until outW) {
            val x = ox * step
            val uvX = x shr 1
            val yy = (yBuf.get(yRow + x * yPixStride).toInt() and 0xFF) - 16
            val uu = (uBuf.get(uRow + uvX * uPixStride).toInt() and 0xFF) - 128
            val vv = (vBuf.get(vRow + uvX * vPixStride).toInt() and 0xFF) - 128
            val y1192 = 1192 * yy.coerceAtLeast(0)
            val r = ((y1192 + 1634 * vv) shr 10).coerceIn(0, 255)
            val g = ((y1192 - 833 * vv - 400 * uu) shr 10).coerceIn(0, 255)
            val b = ((y1192 + 2066 * uu) shr 10).coerceIn(0, 255)
            pixels[oy * outW + ox] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }
    return Bitmap.createBitmap(pixels, outW, outH, Bitmap.Config.ARGB_8888)
}
