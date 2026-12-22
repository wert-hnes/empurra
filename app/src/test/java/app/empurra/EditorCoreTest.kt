package app.empurra

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorCoreTest {
    @Test
    fun linearKeyframesInterpolateAtTimelinePosition() {
        val animation = FloatAnimation(
            defaultValue = 0f,
            keyframes = listOf(
                FloatKeyframe(0L, 10f, Interpolation.LINEAR),
                FloatKeyframe(1_000L, 30f, Interpolation.LINEAR)
            )
        )
        assertEquals(20f, animation.valueAt(500L), 0.001f)
    }

    @Test
    fun holdKeyframeKeepsPreviousValueUntilNextKey() {
        val animation = FloatAnimation(
            defaultValue = 0f,
            keyframes = listOf(
                FloatKeyframe(100L, 4f, Interpolation.HOLD),
                FloatKeyframe(900L, 12f, Interpolation.LINEAR)
            )
        )
        assertEquals(4f, animation.valueAt(700L), 0.001f)
        assertEquals(12f, animation.valueAt(900L), 0.001f)
    }

    @Test
    fun bezierCurveIsBoundedByItsEndpointsForDefaultHandles() {
        val animation = FloatAnimation(
            defaultValue = 0f,
            keyframes = listOf(
                FloatKeyframe(0L, 0f),
                FloatKeyframe(1_000L, 1f)
            )
        )
        val middle = animation.valueAt(500L)
        assertTrue(middle > 0f)
        assertTrue(middle < 1f)
        assertEquals(0f, animation.valueAt(0L), 0.001f)
        assertEquals(1f, animation.valueAt(1_000L), 0.001f)
    }

    @Test
    fun normalizedTimelinePositionClampsOutsideClip() {
        assertEquals(0f, normalizedTimelinePosition(50L, 100L, 500L), 0.001f)
        assertEquals(0.5f, normalizedTimelinePosition(350L, 100L, 500L), 0.001f)
        assertEquals(1f, normalizedTimelinePosition(900L, 100L, 500L), 0.001f)
    }

    @Test
    fun effectCatalogContainsPriorityEffects() {
        val ids = EmpurraEffectCatalog.definitions.map { it.id }.toSet()
        assertTrue(ids.contains("wave_warp"))
        assertTrue(ids.contains("time_slice"))
        assertTrue(ids.contains("deep_glow"))
        assertTrue(ids.contains("turbulent_displacement"))
        assertTrue(ids.contains("saber"))
    }

    @Test
    fun projectValidationRejectsDuplicateLayerIdsAndInvalidFps() {
        val project = EditorProjectDocument(
            name = "Test",
            fps = 17,
            layers = listOf(
                EditorLayer(1L, "Video", EditorLayerType.VIDEO),
                EditorLayer(1L, "Text", EditorLayerType.TEXT, text = "Hello")
            )
        )
        val errors = validateProject(project)
        assertFalse(errors.isEmpty())
        assertTrue(errors.any { it.contains("frame rate") })
        assertTrue(errors.any { it.contains("unique") })
    }
}
