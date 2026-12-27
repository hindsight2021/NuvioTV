package com.nuvio.tv.retrotv.ui.fake

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.annotation.RawRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.RawResourceDataSource
import androidx.media3.exoplayer.ExoPlayer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TAG_ALPHA = "StackedAlphaVideo"

private const val VERTEX_SHADER = """
    attribute vec4 aPosition;
    attribute vec2 aTexCoord;
    uniform mat4 uTexMatrix;
    varying vec2 vRgbCoord;
    varying vec2 vAlphaCoord;
    void main() {
        gl_Position = aPosition;
        // Video frame is stacked vertically: top half = RGB, bottom half = grayscale Alpha.
        // OpenGL SurfaceTexture v=0 is bottom of image, v=1 is top of image BEFORE uTexMatrix,
        // wait: uTexMatrix flips Y from top-left Android coordinates to GL bottom-left!
        // Mapping raw [0..1] top-down UV before uTexMatrix:
        //   RGB sits in top half    -> rawY in [0.0, 0.5] -> GL input y in [0.5, 1.0]
        //   Alpha sits in bottom    -> rawY in [0.5, 1.0] -> GL input y in [0.0, 0.5]
        vec2 rgbIn = vec2(aTexCoord.x, 0.502 + aTexCoord.y * 0.496);
        vec2 alphaIn = vec2(aTexCoord.x, 0.002 + aTexCoord.y * 0.496);
        vRgbCoord = (uTexMatrix * vec4(rgbIn, 0.0, 1.0)).xy;
        vAlphaCoord = (uTexMatrix * vec4(alphaIn, 0.0, 1.0)).xy;
    }
"""

private const val FRAGMENT_SHADER = """
    #extension GL_OES_EGL_image_external : require
    precision mediump float;
    uniform samplerExternalOES sTexture;
    varying vec2 vRgbCoord;
    varying vec2 vAlphaCoord;
    void main() {
        vec3 rgb = texture2D(sTexture, vRgbCoord).rgb;
        float a = texture2D(sTexture, vAlphaCoord).r;
        // Smooth out faint H.264 compression noise in pure transparent regions
        a = smoothstep(0.05, 0.96, a);
        // TextureView expects premultiplied RGBA
        gl_FragColor = vec4(rgb * a, a);
    }
"""

/**
 * Hardware-accelerated 60 FPS transparent video view for Android TV (NVIDIA Shield / Google TV).
 * Decodes a standard H.264 Stacked-Alpha MP4 (top half = RGB, bottom half = Alpha mask) via Media3 ExoPlayer
 * directly into an OpenGL ES 2.0 TextureView surface so Stormy McDaniels composites cleanly OVER
 * the live Maritimes weather map / Doppler radar and UNDER the top header & lower-third chyron!
 */
@OptIn(UnstableApi::class)
@Composable
fun StackedAlphaRawVideoView(
    @RawRes rawResId: Int,
    playbackSpeed: Float = 1.0f,
    isPlaying: Boolean = true,
    modifier: Modifier = Modifier,
    onFirstFrame: () -> Unit = {}
) {
    val context = LocalContext.current
    val latestOnFirstFrame by rememberUpdatedState(onFirstFrame)
    val lastAppliedSpeedRef = remember { floatArrayOf(1.0f) }

    val player = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }

    val renderer = remember(player) {
        StackedAlphaGlRenderer(
            onSurfaceReady = { surface ->
                Handler(Looper.getMainLooper()).post {
                    runCatching { player.setVideoSurface(surface) }
                }
            },
            onSurfaceDestroyed = {
                Handler(Looper.getMainLooper()).post {
                    runCatching { player.clearVideoSurface() }
                }
            },
            onFirstFrame = {
                Handler(Looper.getMainLooper()).post { latestOnFirstFrame() }
            }
        )
    }

    LaunchedEffect(player, rawResId) {
        runCatching {
            val uri = RawResourceDataSource.buildRawResourceUri(rawResId)
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.playWhenReady = isPlaying
        }.onFailure {
            Log.w(TAG_ALPHA, "Failed to load raw alpha video $rawResId", it)
        }
    }

    LaunchedEffect(player, playbackSpeed, isPlaying) {
        runCatching {
            val quantized = ((playbackSpeed.coerceIn(0.65f, 1.30f) * 20f).roundToInt() / 20f)
            if (abs(quantized - lastAppliedSpeedRef[0]) >= 0.045f) {
                lastAppliedSpeedRef[0] = quantized
                player.setPlaybackParameters(PlaybackParameters(quantized))
            }
            if (player.playWhenReady != isPlaying) {
                player.playWhenReady = isPlaying
            }
        }
    }

    DisposableEffect(player, renderer) {
        onDispose {
            runCatching { player.clearVideoSurface() }
            runCatching { player.stop() }
            runCatching { player.release() }
            renderer.release()
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                isOpaque = false
                surfaceTextureListener = renderer
            }
        },
        modifier = modifier
    )
}

private class StackedAlphaGlRenderer(
    private val onSurfaceReady: (Surface) -> Unit,
    private val onSurfaceDestroyed: () -> Unit,
    private val onFirstFrame: () -> Unit
) : TextureView.SurfaceTextureListener {

    private var glThread: HandlerThread? = null
    private var glHandler: Handler? = null
    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var program = 0
    private var oesTexId = 0
    private var videoTexture: SurfaceTexture? = null
    private var videoSurface: Surface? = null
    private var viewWidth = 1
    private var viewHeight = 1
    private val released = AtomicBoolean(false)
    private val firstFrameReported = AtomicBoolean(false)
    private val stMatrix = FloatArray(16)

    private val quadBuffer: FloatBuffer = ByteBuffer.allocateDirect(16 * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            // (x, y, u, v) triangle strip — GL v=0 bottom, v=1 top
            put(
                floatArrayOf(
                    -1f, -1f, 0f, 0f,
                     1f, -1f, 1f, 0f,
                    -1f,  1f, 0f, 1f,
                     1f,  1f, 1f, 1f
                )
            )
            position(0)
        }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        if (released.get()) return
        viewWidth = width.coerceAtLeast(1)
        viewHeight = height.coerceAtLeast(1)
        val ht = HandlerThread("StackedAlphaGL").apply { start() }
        glThread = ht
        val h = Handler(ht.looper)
        glHandler = h
        h.post { initGl(surface) }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        viewWidth = width.coerceAtLeast(1)
        viewHeight = height.coerceAtLeast(1)
        glHandler?.post { drawFrame() }
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        onSurfaceDestroyed()
        val h = glHandler
        if (h != null) {
            h.post { cleanupGl() }
        }
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    fun release() {
        if (!released.compareAndSet(false, true)) return
        val h = glHandler
        val ht = glThread
        glHandler = null
        glThread = null
        if (h != null) {
            h.post {
                cleanupGl()
                ht?.quitSafely()
            }
        } else {
            ht?.quitSafely()
        }
    }

    private fun initGl(outputTexture: SurfaceTexture) {
        try {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return

            val attribs = intArrayOf(
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            EGL14.eglChooseConfig(eglDisplay, attribs, 0, configs, 0, 1, numConfigs, 0)
            val cfg = configs[0] ?: return

            val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
            eglContext = EGL14.eglCreateContext(eglDisplay, cfg, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
            val surfAttribs = intArrayOf(EGL14.EGL_NONE)
            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, cfg, outputTexture, surfAttribs, 0)
            if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) return

            program = buildProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            val tex = IntArray(1)
            GLES20.glGenTextures(1, tex, 0)
            oesTexId = tex[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            // Clear to full transparent immediately so there is never an opaque frame
            GLES20.glViewport(0, 0, viewWidth, viewHeight)
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            EGL14.eglSwapBuffers(eglDisplay, eglSurface)

            Matrix.setIdentityM(stMatrix, 0)
            val vt = SurfaceTexture(oesTexId)
            vt.setOnFrameAvailableListener { glHandler?.post { drawFrame() } }
            videoTexture = vt
            val vs = Surface(vt)
            videoSurface = vs
            onSurfaceReady(vs)
        } catch (t: Throwable) {
            Log.w(TAG_ALPHA, "EGL init failed", t)
            cleanupGl()
        }
    }

    private fun drawFrame() {
        val vt = videoTexture ?: return
        if (eglDisplay == EGL14.EGL_NO_DISPLAY || eglSurface == EGL14.EGL_NO_SURFACE || program == 0) return
        try {
            vt.updateTexImage()
            vt.getTransformMatrix(stMatrix)

            GLES20.glViewport(0, 0, viewWidth, viewHeight)
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

            GLES20.glUseProgram(program)
            val aPos = GLES20.glGetAttribLocation(program, "aPosition")
            val aTex = GLES20.glGetAttribLocation(program, "aTexCoord")
            val uMat = GLES20.glGetUniformLocation(program, "uTexMatrix")
            val uTex = GLES20.glGetUniformLocation(program, "sTexture")

            quadBuffer.position(0)
            GLES20.glEnableVertexAttribArray(aPos)
            GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)

            quadBuffer.position(2)
            GLES20.glEnableVertexAttribArray(aTex)
            GLES20.glVertexAttribPointer(aTex, 2, GLES20.GL_FLOAT, false, 16, quadBuffer)

            GLES20.glUniformMatrix4fv(uMat, 1, false, stMatrix, 0)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
            GLES20.glUniform1i(uTex, 0)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            EGL14.eglSwapBuffers(eglDisplay, eglSurface)

            if (firstFrameReported.compareAndSet(false, true)) {
                onFirstFrame()
            }
        } catch (t: Throwable) {
            Log.w(TAG_ALPHA, "drawFrame error", t)
        }
    }

    private fun cleanupGl() {
        runCatching { videoSurface?.release() }
        videoSurface = null
        runCatching { videoTexture?.setOnFrameAvailableListener(null); videoTexture?.release() }
        videoTexture = null
        if (oesTexId != 0) {
            runCatching { GLES20.glDeleteTextures(1, intArrayOf(oesTexId), 0) }
            oesTexId = 0
        }
        if (program != 0) {
            runCatching { GLES20.glDeleteProgram(program) }
            program = 0
        }
        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
            if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
            EGL14.eglTerminate(eglDisplay)
        }
        eglSurface = EGL14.EGL_NO_SURFACE
        eglContext = EGL14.EGL_NO_CONTEXT
        eglDisplay = EGL14.EGL_NO_DISPLAY
    }

    private fun buildProgram(vs: String, fs: String): Int {
        val v = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val f = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        if (v == 0 || f == 0) return 0
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        GLES20.glDeleteShader(v)
        GLES20.glDeleteShader(f)
        return p
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) {
            Log.e(TAG_ALPHA, "Shader compile error: ${GLES20.glGetShaderInfoLog(s)}")
            GLES20.glDeleteShader(s)
            return 0
        }
        return s
    }
}
