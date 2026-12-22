package app.empurra

import kotlin.math.abs
import kotlin.math.pow

/**
 * Shared project model for the EMPURRA editor.
 *
 * Timeline time is stored in milliseconds. Layer transforms and effect values are
 * evaluated from the same keyframe representation so preview and export can share
 * one deterministic source of truth.
 */
internal enum class EditorLayerType {
    VIDEO, IMAGE, TEXT, AUDIO, NULL, ADJUSTMENT, CAMERA_2D, CAMERA_3D, PARTICLES
}

internal enum class Interpolation { HOLD, LINEAR, BEZIER }

internal data class Vector3(val x: Float = 0f, val y: Float = 0f, val z: Float = 0f)

internal data class Transform3D(
    val position: Vector3 = Vector3(),
    val scale: Vector3 = Vector3(1f, 1f, 1f),
    val rotation: Vector3 = Vector3(),
    val opacity: Float = 1f,
    val anchor: Vector3 = Vector3()
)

internal data class BezierHandles(
    val inX: Float = -0.22f,
    val inY: Float = 0f,
    val outX: Float = 0.22f,
    val outY: Float = 0f
)

internal data class FloatKeyframe(
    val timeMs: Long,
    val value: Float,
    val interpolation: Interpolation = Interpolation.BEZIER,
    val handles: BezierHandles = BezierHandles()
)

internal data class FloatAnimation(
    val defaultValue: Float,
    val keyframes: List<FloatKeyframe> = emptyList()
) {
    fun valueAt(timeMs: Long): Float = evaluateFloatAnimation(this, timeMs)
}

internal data class TransformAnimation(
    val x: FloatAnimation = FloatAnimation(0f),
    val y: FloatAnimation = FloatAnimation(0f),
    val z: FloatAnimation = FloatAnimation(0f),
    val scaleX: FloatAnimation = FloatAnimation(1f),
    val scaleY: FloatAnimation = FloatAnimation(1f),
    val scaleZ: FloatAnimation = FloatAnimation(1f),
    val rotationX: FloatAnimation = FloatAnimation(0f),
    val rotationY: FloatAnimation = FloatAnimation(0f),
    val rotationZ: FloatAnimation = FloatAnimation(0f),
    val opacity: FloatAnimation = FloatAnimation(1f)
) {
    fun evaluate(timeMs: Long) = Transform3D(
        position = Vector3(x.valueAt(timeMs), y.valueAt(timeMs), z.valueAt(timeMs)),
        scale = Vector3(scaleX.valueAt(timeMs), scaleY.valueAt(timeMs), scaleZ.valueAt(timeMs)),
        rotation = Vector3(rotationX.valueAt(timeMs), rotationY.valueAt(timeMs), rotationZ.valueAt(timeMs)),
        opacity = opacity.valueAt(timeMs).coerceIn(0f, 1f)
    )
}

internal data class EffectParameter(
    val id: String,
    val label: String,
    val min: Float,
    val max: Float,
    val default: Float,
    val unit: String = ""
)

internal data class EffectDefinition(
    val id: String,
    val name: String,
    val category: String,
    val parameters: List<EffectParameter>,
    val gpuPreview: Boolean = false
)

internal data class EffectInstance(
    val definitionId: String,
    val enabled: Boolean = true,
    val values: Map<String, Float> = emptyMap(),
    val animatedValues: Map<String, FloatAnimation> = emptyMap()
) {
    fun value(parameter: EffectParameter, timeMs: Long): Float =
        animatedValues[parameter.id]?.valueAt(timeMs)
            ?: values[parameter.id]
            ?: parameter.default
}

internal data class ParticleSettings(
    val count: Int = 120,
    val lifetimeSeconds: Float = 2f,
    val speed: Float = 80f,
    val spreadDegrees: Float = 360f,
    val size: Float = 4f,
    val gravity: Vector3 = Vector3(0f, 40f, 0f),
    val seed: Int = 1
)

internal data class EditorLayer(
    val id: Long,
    val name: String,
    val type: EditorLayerType,
    val startMs: Long = 0L,
    val durationMs: Long = 5_000L,
    val sourceUri: String? = null,
    val parentId: Long? = null,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val transform: TransformAnimation = TransformAnimation(),
    val effects: List<EffectInstance> = emptyList(),
    val text: String = "",
    val particles: ParticleSettings? = null
)

internal data class EditorProjectDocument(
    val schemaVersion: Int = 1,
    val name: String,
    val width: Int = 1440,
    val height: Int = 2560,
    val fps: Int = 60,
    val backgroundArgb: Long = 0xFF000000,
    val durationMs: Long = 30_000L,
    val layers: List<EditorLayer> = emptyList()
)

internal object EmpurraEffectCatalog {
    val definitions: List<EffectDefinition> = listOf(
        EffectDefinition("gaussian_blur", "Gaussian Blur", "BLUR", listOf(EffectParameter("radius", "Radius", 0f, 100f, 12f, "px"))),
        EffectDefinition("exposure", "Exposure", "COLOR & LIGHT", listOf(EffectParameter("exposure", "Exposure", -5f, 5f, 0f, "EV"))),
        EffectDefinition("gradient_map", "Gradient Map", "COLOR & LIGHT", listOf(EffectParameter("amount", "Amount", 0f, 1f, 1f))),
        EffectDefinition("invert", "Invert", "COLOR & LIGHT", listOf(EffectParameter("amount", "Amount", 0f, 1f, 1f))),
        EffectDefinition("wave_warp", "Wave Warp", "DISTORTION", listOf(
            EffectParameter("height", "Height", 0f, 200f, 24f, "px"),
            EffectParameter("width", "Width", 10f, 1000f, 180f, "px"),
            EffectParameter("direction", "Direction", -180f, 180f, 0f, "°"),
            EffectParameter("speed", "Speed", -5f, 5f, 1f, "Hz")
        ), gpuPreview = true),
        EffectDefinition("turbulent_displacement", "Turbulent Displacement", "DISTORTION", listOf(
            EffectParameter("amount", "Amount", 0f, 300f, 35f, "px"),
            EffectParameter("size", "Size", 1f, 500f, 80f, "px"),
            EffectParameter("evolution", "Evolution", 0f, 360f, 0f, "°")
        )),
        EffectDefinition("edge_line", "Edge Line", "DISTORTION", listOf(EffectParameter("threshold", "Threshold", 0f, 1f, 0.35f), EffectParameter("width", "Width", 1f, 12f, 2f, "px"))),
        EffectDefinition("deep_glow", "Deep Glow", "GLOW & GRADIENTS", listOf(EffectParameter("intensity", "Intensity", 0f, 5f, 1.5f), EffectParameter("radius", "Radius", 0f, 200f, 40f, "px"))),
        EffectDefinition("saber", "Saber", "GLOW & GRADIENTS", listOf(EffectParameter("core_size", "Core Size", 1f, 40f, 8f, "px"), EffectParameter("glow", "Glow", 0f, 5f, 2f))),
        EffectDefinition("fractal_noise", "Fractal Noise", "PROCEDURAL", listOf(EffectParameter("scale", "Scale", 1f, 500f, 80f, "px"), EffectParameter("contrast", "Contrast", 0f, 3f, 1f))),
        EffectDefinition("psykoblobs", "Psykoblobs", "PROCEDURAL", listOf(EffectParameter("complexity", "Complexity", 1f, 12f, 5f), EffectParameter("speed", "Speed", 0f, 5f, 1f))),
        EffectDefinition("camera_shake", "Camera Shake", "MOVEMENT", listOf(EffectParameter("amplitude", "Amplitude", 0f, 100f, 8f, "px"), EffectParameter("frequency", "Frequency", 0f, 30f, 4f, "Hz"))),
        EffectDefinition("time_slice", "Time Slice", "TIME", listOf(EffectParameter("offset", "Slice Offset", -500f, 500f, 80f, "ms"), EffectParameter("slices", "Slices", 2f, 80f, 12f))),
        EffectDefinition("time_echo", "Time Echo", "TIME", listOf(EffectParameter("echoes", "Echoes", 1f, 12f, 4f), EffectParameter("decay", "Decay", 0f, 1f, 0.65f))),
        EffectDefinition("beat_pulse", "Beat Pulse", "MUSIC", listOf(EffectParameter("amount", "Amount", 0f, 2f, 0.25f))),
        EffectDefinition("copy_bg", "Copy BG", "OTHER", emptyList())
    )

    fun find(id: String): EffectDefinition? = definitions.firstOrNull { it.id == id }
}

internal fun evaluateFloatAnimation(animation: FloatAnimation, timeMs: Long): Float {
    val keys = animation.keyframes.sortedBy { it.timeMs }
    if (keys.isEmpty()) return animation.defaultValue
    if (timeMs <= keys.first().timeMs) return keys.first().value
    if (timeMs >= keys.last().timeMs) return keys.last().value
    val rightIndex = keys.indexOfFirst { it.timeMs >= timeMs }.coerceAtLeast(1)
    val left = keys[rightIndex - 1]
    val right = keys[rightIndex]
    if (left.interpolation == Interpolation.HOLD) return left.value
    val span = (right.timeMs - left.timeMs).coerceAtLeast(1L).toFloat()
    val targetX = ((timeMs - left.timeMs) / span).coerceIn(0f, 1f)
    if (left.interpolation == Interpolation.LINEAR) return left.value + (right.value - left.value) * targetX

    fun cubic(a: Float, b: Float, c: Float, d: Float, t: Float): Float {
        val u = 1f - t
        return u * u * u * a + 3f * u * u * t * b + 3f * u * t * t * c + t * t * t * d
    }
    val x1 = left.handles.outX.coerceIn(0f, 1f)
    val x2 = (1f + right.handles.inX).coerceIn(0f, 1f)
    val y1 = left.value + left.handles.outY
    val y2 = right.value + right.handles.inY
    var low = 0f
    var high = 1f
    repeat(20) {
        val mid = (low + high) / 2f
        if (cubic(0f, x1, x2, 1f, mid) < targetX) low = mid else high = mid
    }
    return cubic(left.value, y1, y2, right.value, (low + high) / 2f)
}

internal fun normalizedTimelinePosition(timeMs: Long, startMs: Long, durationMs: Long): Float {
    if (durationMs <= 0L) return 0f
    return ((timeMs - startMs).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}

internal fun validateProject(project: EditorProjectDocument): List<String> {
    val errors = mutableListOf<String>()
    if (project.width !in 16..8192) errors += "Project width must be between 16 and 8192."
    if (project.height !in 16..8192) errors += "Project height must be between 16 and 8192."
    if (project.fps !in setOf(24, 25, 30, 48, 50, 60, 120)) errors += "Unsupported project frame rate."
    if (project.durationMs <= 0L) errors += "Project duration must be positive."
    val ids = project.layers.map { it.id }
    if (ids.distinct().size != ids.size) errors += "Layer IDs must be unique."
    val knownIds = ids.toSet()
    project.layers.forEach { layer ->
        if (layer.startMs < 0L || layer.durationMs <= 0L) errors += "Layer ${layer.name} has an invalid time range."
        if (layer.parentId != null && layer.parentId !in knownIds) errors += "Layer ${layer.name} references a missing parent."
        if (layer.type == EditorLayerType.TEXT && layer.text.isBlank()) errors += "Text layer ${layer.name} is empty."
        layer.effects.forEach { effect ->
            if (EmpurraEffectCatalog.find(effect.definitionId) == null) errors += "Unknown effect: ${effect.definitionId}."
        }
    }
    return errors
}
