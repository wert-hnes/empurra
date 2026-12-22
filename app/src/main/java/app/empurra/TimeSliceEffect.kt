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

@UnstableApi
internal class TimeSliceEffect(
    private val offsetPx: Float,
    private val slices: Int
) : GlEffect {
    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = offsetPx <= 0.1f
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): androidx.media3.effect.GlShaderProgram =
        TimeSliceShaderProgram(context, useHdr, offsetPx, slices)
}

@UnstableApi
private class TimeSliceShaderProgram(
    context: Context,
    useHdr: Boolean,
    private val offsetPx: Float,
    private val slices: Int
) : BaseGlShaderProgram(useHdr, 1) {
    private val program: GlProgram
    private var frameWidth = 1
    private var frameHeight = 1

    init {
        try {
            program = GlProgram(context, "shaders/vertex_shader_time_slice.glsl", "shaders/fragment_shader_time_slice.glsl")
        } catch (e: IOException) {
            throw VideoFrameProcessingException(e)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
        program.setBufferAttribute("aFramePosition", GlUtil.getNormalizedCoordinateBounds(), GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE)
        val identity = GlUtil.create4x4IdentityMatrix()
        program.setFloatsUniform("uTransformationMatrix", identity)
        program.setFloatsUniform("uTexTransformationMatrix", identity)
        program.setFloatUniform("uOffsetPx", offsetPx.coerceIn(0f, 240f))
        program.setFloatUniform("uSlices", slices.coerceIn(2, 80).toFloat())
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        frameWidth = inputWidth
        frameHeight = inputHeight
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setFloatsUniform("uResolution", floatArrayOf(frameWidth.toFloat(), frameHeight.toFloat()))
            program.setFloatUniform("uTime", presentationTimeUs / 1_000_000f)
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }
}
