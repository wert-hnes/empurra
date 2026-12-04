package app.empurra

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import java.io.IOException
import kotlin.math.PI

enum class WaveShape(val label: String) { SINE("Синус"), TRIANGLE("Треугольник"), SAWTOOTH("Пила"), SQUARE("Квадрат") }
enum class WavePinning(val label: String) { NONE("Нет"), ALL_EDGES("Все края"), HORIZONTAL("Сверху / снизу"), VERTICAL("Слева / справа") }

data class WaveWarpSettings(
    val enabled: Boolean = true,
    val shape: WaveShape = WaveShape.SINE,
    val heightPx: Float = 24f,
    val widthPx: Float = 180f,
    val directionDegrees: Float = 0f,
    val speedHz: Float = 0.5f,
    val phaseDegrees: Float = 0f,
    val pinning: WavePinning = WavePinning.NONE
)

@UnstableApi
class WaveWarpEffect(private val settings: WaveWarpSettings) : GlEffect {
    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean =
        !settings.enabled || settings.heightPx <= 0.001f

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): androidx.media3.effect.GlShaderProgram {
        return WaveWarpShaderProgram(context, useHdr, settings)
    }
}

@UnstableApi
private class WaveWarpShaderProgram(
    context: Context,
    useHdr: Boolean,
    private val settings: WaveWarpSettings
) : BaseGlShaderProgram(useHdr, 1) {
    private val program: GlProgram

    init {
        try {
            program = GlProgram(context, "shaders/vertex_shader_wave_warp.glsl", "shaders/fragment_shader_wave_warp.glsl")
        } catch (e: IOException) {
            throw VideoFrameProcessingException(e)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
        program.setBufferAttribute("aFramePosition", GlUtil.getNormalizedCoordinateBounds(), GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE)
        val identity = GlUtil.create4x4IdentityMatrix()
        program.setFloatsUniform("uTransformationMatrix", identity)
        program.setFloatsUniform("uTexTransformationMatrix", identity)
        program.setFloatUniform("uAmplitudePx", settings.heightPx)
        program.setFloatUniform("uWavelengthPx", settings.widthPx.coerceAtLeast(1f))
        program.setFloatUniform("uDirection", (settings.directionDegrees * PI / 180.0).toFloat())
        program.setFloatUniform("uSpeedHz", settings.speedHz)
        program.setFloatUniform("uPhase", (settings.phaseDegrees * PI / 180.0).toFloat())
        program.setFloatUniform("uWaveShape", settings.shape.ordinal.toFloat())
        program.setFloatUniform("uPinning", settings.pinning.ordinal.toFloat())
    }

    private var frameWidth = 1
    private var frameHeight = 1

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        frameWidth = inputWidth
        frameHeight = inputHeight
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setFloatUniform("uTime", presentationTimeUs / 1_000_000f)
            program.setFloatsUniform("uResolution", floatArrayOf(frameWidth.toFloat(), frameHeight.toFloat()))
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }
}
