package sample.preview

import android.os.Build
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.platform.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.*
import androidx.navigation3.runtime.*
import androidx.navigation3.ui.NavDisplay
import cm.naxa.app.presentation.*
import kotlinx.serialization.Serializable
import org.junit.*
import org.junit.runner.RunWith
import kotlin.math.abs
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[26,35], qualifiers="w360dp-h760dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutputTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()

    private fun format(rtl:Boolean, large:Boolean) {
        val captions=when {
            rtl-> listOf("المحاسبة","مصنف Excel")
            large->listOf("Accounting","Excel workbook")
            else->listOf("Comptabilité","Classeur Excel")
        }
        val events=mutableListOf<Boolean>()
        val enabled=mutableStateOf(true)
        ui.setContent {
            val density=LocalDensity.current
            var second by remember { mutableStateOf(false) }
            CompositionLocalProvider(LocalLayoutDirection provides (if(rtl) LayoutDirection.Rtl else LayoutDirection.Ltr),
                LocalDensity provides Density(density.density,if(large)2f else 1.3f)) {
                MaterialTheme(colorScheme=if(rtl)darkColorScheme() else lightColorScheme()) {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(top=32.dp)) {
                        Box(Modifier.width(282.dp)){
                            cm.naxa.app.NaxaBinarySegmentedControl(second,captions[0],captions[1],enabled.value) { events.add(it);second=it }
                        }
                    }
                }
            }
        }
        val tabs=captions.map { ui.onNodeWithText(it) }
        fun bounds()=tabs.map { tab ->
            tab.assertIsEnabled().assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val b=tab.fetchSemanticsNode()
            check(b.boundsInWindow.width+1>=b.size.width && b.boundsInWindow.height+1>=b.size.height)
            b.boundsInWindow
        }
        tabs[0].assertIsSelected()
        val b=bounds()
        if(large)check(b[0].bottom<=b[1].top)else check(b[0].right<=b[1].left)
        for(i in listOf(1,0)){
            tabs[i].performTouchInput { click() }
            ui.waitForIdle()
            tabs[i].assertIsSelected()
            tabs[1-i].assertIsNotSelected()
            check(bounds()==b)
            ui.onAllNodes(isSelected()).assertCountEquals(1)
        }
        ui.runOnIdle { enabled.value=false }
        ui.waitForIdle()
        tabs[1].assertIsNotEnabled().performTouchInput { click() }
        tabs[0].assertIsSelected()
        ui.runOnIdle { check(events==listOf(true,false)) }
        println("SWITCH sdk="+Build.VERSION.SDK_INT+" rtl="+rtl+" large="+large+" changes="+events.size)
    }
    @Test fun formatFr()=format(false,false)
    @Test fun formatAr()=format(true,true)
    @Test fun formatEn()=format(false,true)
}
