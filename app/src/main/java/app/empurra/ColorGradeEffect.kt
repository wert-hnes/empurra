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

internal data class ColorGradeSettings(
    val invertAmount: Float = 0f,
    val exposureEv: Float = 0f
)

@UnstableApi
internal class ColorGradeEffect(private val settings: ColorGradeSettings) : GlEffect {
    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean =
        settings.invertAmount <= 0.0001f && kotlin.math.abs(settings.exposureEv) <= 0.0001f

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): androidx.media3.effect.GlShaderProgram =
        ColorGradeShaderProgram(context, useHdr, settings)
}

@UnstableApi
private class ColorGradeShaderProgram(
    context: Context,
    useHdr: Boolean,
    private val settings: ColorGradeSettings
) : BaseGlShaderProgram(useHdr, 1) {
    private val program: GlProgram

    init {
        try {
            program = GlProgram(context, "shaders/vertex_shader_color_grade.glsl", "shaders/fragment_shader_color_grade.glsl")
        } catch (e: IOException) {
            throw VideoFrameProcessingException(e)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
        program.setBufferAttribute("aFramePosition", GlUtil.getNormalizedCoordinateBounds(), GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE)
        val identity = GlUtil.create4x4IdentityMatrix()
        program.setFloatsUniform("uTransformationMatrix", identity)
        program.setFloatsUniform("uTexTransformationMatrix", identity)
        program.setFloatUniform("uInvertAmount", settings.invertAmount.coerceIn(0f, 1f))
        program.setFloatUniform("uExposureEv", settings.exposureEv.coerceIn(-5f, 5f))
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size = Size(inputWidth, inputHeight)

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }
}
