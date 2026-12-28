package app.clearmotion.ui.editor

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.ui.geometry.Offset
import app.clearmotion.engine.NativeEngine
import app.clearmotion.model.Layer
import app.clearmotion.model.XmlNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31, 36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BugFixVerificationTest {
    @Test
    fun setPictureRetainsPixelsAfterSourceBitmapRecycle() {
        val engine = NativeEngine(NativeEngine.Backend.GANESH)
        try {
            val uri = "content://test/photo.jpg"
            val src = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            Canvas(src).drawColor(Color.MAGENTA)
            assertTrue(engine.setPicture(uri, src))
            // Simulate MediaLibrary.prepareLocked recycling the decoded bitmap right after upload
            src.recycle()

            engine.setScene(
                """
                <scene width="200" height="200" fps="30" startTime="0" endTime="1000" bgColor="#FF000000">
                  <shape id="1" label="photo" startTime="0" endTime="1000" fillType="media" fillImage="$uri" mediaFillMode="fill" s=".rect">
                    <transform><location value="100,100,0" /></transform>
                    <property name="size" type="vec2" value="80,80" />
                  </shape>
                </scene>
                """.trimIndent(),
            )
            val bytes = engine.still(0.0, 200, 200)!!
            // Center pixel (100, 100) RGBA in copyPixelsToBuffer
            val idx = (100 * 200 + 100) * 4
            val r = bytes[idx].toInt() and 0xFF
            val g = bytes[idx + 1].toInt() and 0xFF
            val b = bytes[idx + 2].toInt() and 0xFF
            assertTrue("Expected magenta photo pixel, got ($r,$g,$b)", r > 200 && g < 30 && b > 200)
            // Must not be the fallback #333B48 gray box
            assertNotEquals(Color.rgb(0x33, 0x3B, 0x48), Color.rgb(r, g, b))
        } finally {
            engine.close()
        }
    }

    @Test
    fun cornerRadiusHandleRoundTripsWithoutCollidingWithAdjacentHandles() {
        val quad = listOf(
            Offset(100f, 100f),
            Offset(500f, 100f),
            Offset(500f, 400f),
            Offset(100f, 400f),
        )
        for (targetR in listOf(0f, 25f, 75f, 150f)) {
            val layer = Layer(
                XmlNode(
                    "shape",
                    mapOf("id" to "1", "s" to ".roundrect"),
                    listOf(
                        XmlNode("property", mapOf("name" to "size", "type" to "vec2", "value" to "200,150")),
                        XmlNode("property", mapOf("name" to "cornerRadius", "type" to "float", "value" to "$targetR")),
                    ),
                ),
            )
            val pos = cornerHandlePos(layer, quad)
            val u = (pos.x - quad[0].x) / (quad[1].x - quad[0].x)
            assertTrue("Corner handle $u should stay separated from top-left (0) and top-mid (0.5)", u in 0.10f..0.46f)
            val recovered = cornerRadiusFromPoint(layer, quad, pos)
            assertEquals(targetR, recovered, 0.25f)
        }
    }

    @Test
    fun manifestDeclaresLegacyAndModernMediaPermissions() {
        val context = RuntimeEnvironment.getApplication()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requested = info.requestedPermissions?.toSet().orEmpty()
        if (android.os.Build.VERSION.SDK_INT <= 32) {
            assertTrue("READ_EXTERNAL_STORAGE must be active on Android <= 12", android.Manifest.permission.READ_EXTERNAL_STORAGE in requested)
        } else {
            assertTrue(android.Manifest.permission.READ_MEDIA_IMAGES in requested)
            assertTrue(android.Manifest.permission.READ_MEDIA_VIDEO in requested)
            assertTrue(android.Manifest.permission.READ_MEDIA_AUDIO in requested)
        }
    }
}
