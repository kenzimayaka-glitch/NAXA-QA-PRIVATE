package sample.preview

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.*
import cm.naxa.app.presentation.PhotoLead
import org.junit.*
import org.junit.runner.RunWith
import kotlin.math.abs
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[26,35], qualifiers="w360dp-h760dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HeaderPixelsTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    @Test fun zoomAndReset() {
        val enabled=mutableStateOf(true)
        val distance=mutableIntStateOf(0)
        val target=object:Painter() {
            override val intrinsicSize=Size.Unspecified
            override fun DrawScope.onDraw() {
                drawRect(Color.Red)
                drawRect(Color.Green,Offset(size.width*.20f,0f),Size(size.width*.10f,size.height))
            }
        }
        ui.setContent {
            MaterialTheme {
                PhotoLead(target,288.dp,enabled.value,{distance.intValue},"plane",Modifier.testTag("surface")){
                    Text("Titre",Modifier.testTag("heading"))
                }
            }
        }
        val lead=ui.onNodeWithTag("surface")
        val title=ui.onNodeWithTag("heading")
        val base=title.assertIsDisplayed().fetchSemanticsNode().boundsInWindow
        val height=lead.fetchSemanticsNode().size.height
        fun position(name:String,offset:Int,moving:Boolean):Float {
            ui.runOnIdle { distance.intValue=offset;enabled.value=moving }
            ui.waitForIdle()
            val p=lead.captureToImage().toPixelMap()
            val row=3
            val marker=(0 until p.width).filter { p[it,row].green>.9f && p[it,row].red<.1f }
            check(marker.isNotEmpty()) {"Missing marker "+name}
            check((0 until p.width).all {
                val color=p[it,row]
                color.alpha>.99f && color.blue<.1f
            }) {"Uncovered top edge "+name}
            val x=(marker.first()+marker.last()+1f)/2f
            val assumed=(if(moving)offset.toFloat()/height else 0f).coerceIn(0f,1f)
            val expected=(.25f-.0375f*assumed)*p.width
            println("PLANE sdk="+Build.VERSION.SDK_INT+" "+name+" x="+x+" expected="+expected+" width="+p.width)
            check(abs(x-expected)<=1f) { "Unexpected plane displacement "+name }
            check(title.fetchSemanticsNode().boundsInWindow==base)
            return x
        }
        val start=position("start",0,true)
        val half=position("half",height/2,true)
        val end=position("full",height,true)
        check(start>half && half>end)
        check(position("beyond",height*2,true)==end)
        check(position("motionOff",height,false)==start)
        check(position("resumed",height/2,true)==half)
        check(position("overscroll",-height,true)==start)
    }
}
