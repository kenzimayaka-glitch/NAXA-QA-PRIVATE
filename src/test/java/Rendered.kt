package qa.synthetic.services.visual
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import kotlin.math.roundToInt

// Draw the actual mounted Compose view to a native Android canvas.
// Robolectric has no SurfaceFlinger. Do not reconstruct the UI from the reference image.
internal fun SemanticsNodeInteraction.drawMounted(rule: AndroidComposeTestRule<*,Harness>):androidx.compose.ui.graphics.ImageBitmap {
    val rect=fetchSemanticsNode().boundsInRoot
    return rule.runOnIdle {
        val host = rule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
        check(rect.width>0 && rect.height>0 && host.isAttachedToWindow)
        val pixels=Bitmap.createBitmap(rect.width.roundToInt(),rect.height.roundToInt(),Bitmap.Config.ARGB_8888)
        val canvas=Canvas(pixels)
        canvas.translate(-rect.left.toFloat(),-rect.top.toFloat())
        host.draw(canvas)
        pixels.asImageBitmap()
    }
}
