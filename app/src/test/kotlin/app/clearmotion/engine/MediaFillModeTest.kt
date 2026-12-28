package app.clearmotion.engine

import android.graphics.RectF
import app.clearmotion.model.MediaFillMode
import app.clearmotion.model.Scene
import app.clearmotion.model.XmlNode
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MediaFillModeTest {
    @Test
    fun mediaFillModeRoundTripsThroughXml() {
        for (mode in MediaFillMode.entries) {
            val node = XmlNode(
                "shape",
                mapOf(
                    "id" to "1",
                    "fillType" to "media",
                    "fillImage" to "content://test/pic.png",
                    "mediaFillMode" to mode.xml,
                ),
            )
            val scene = Scene(Scene.create("t", 1080, 1920, 30, 0).node.copy(children = listOf(node)))
            val parsed = Scene.parse(scene.toXml())
            assertEquals(mode, parsed.layers.single().mediaFill?.mode)
        }
    }

    @Test
    fun computeMediaDstRectCentersFillFitAndStretchWithinBounds() {
        val renderer = SceneRenderer()
        val bounds = RectF(-100f, -100f, 100f, 100f)

        val fillRect = renderer.computeMediaDstRect(400f, 200f, bounds, MediaFillMode.Fill)
        assertEquals(-200f, fillRect.left, 1e-3f)
        assertEquals(-100f, fillRect.top, 1e-3f)
        assertEquals(200f, fillRect.right, 1e-3f)
        assertEquals(100f, fillRect.bottom, 1e-3f)
        assertEquals(bounds.centerX(), fillRect.centerX(), 1e-3f)
        assertEquals(bounds.centerY(), fillRect.centerY(), 1e-3f)

        val fitRect = renderer.computeMediaDstRect(400f, 200f, bounds, MediaFillMode.Fit)
        assertEquals(-100f, fitRect.left, 1e-3f)
        assertEquals(-50f, fitRect.top, 1e-3f)
        assertEquals(100f, fitRect.right, 1e-3f)
        assertEquals(50f, fitRect.bottom, 1e-3f)
        assertEquals(bounds.centerX(), fitRect.centerX(), 1e-3f)
        assertEquals(bounds.centerY(), fitRect.centerY(), 1e-3f)

        val stretchRect = renderer.computeMediaDstRect(400f, 200f, bounds, MediaFillMode.Stretch)
        assertEquals(bounds.left, stretchRect.left, 1e-3f)
        assertEquals(bounds.top, stretchRect.top, 1e-3f)
        assertEquals(bounds.right, stretchRect.right, 1e-3f)
        assertEquals(bounds.bottom, stretchRect.bottom, 1e-3f)

        val portraitBounds = RectF(50f, 100f, 250f, 500f)
        val portraitFit = renderer.computeMediaDstRect(200f, 800f, portraitBounds, MediaFillMode.Fit)
        assertEquals(portraitBounds.centerX(), portraitFit.centerX(), 1e-3f)
        assertEquals(portraitBounds.centerY(), portraitFit.centerY(), 1e-3f)
        assertEquals(100f, portraitFit.width(), 1e-3f)
        assertEquals(400f, portraitFit.height(), 1e-3f)

        val invalid = renderer.computeMediaDstRect(0f, 200f, bounds, MediaFillMode.Fill)
        assertEquals(bounds.left, invalid.left, 1e-3f)
        assertEquals(bounds.top, invalid.top, 1e-3f)
        assertEquals(bounds.right, invalid.right, 1e-3f)
        assertEquals(bounds.bottom, invalid.bottom, 1e-3f)
    }
}
