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

@Serializable data object Page : NavKey

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[26,35], qualifiers="w360dp-h760dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ReturnTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()

    private fun runPath(rtl:Boolean, motion:Boolean) {
        var pops=0
        var opens=0
        val labels=if(rtl) listOf("الكل","متاح") else listOf("Tout","Disponible")
        ui.setContent {
            val density=LocalDensity.current
            val nav=rememberNavBackStack(Root)
            CompositionLocalProvider(LocalLayoutDirection provides (if(rtl) LayoutDirection.Rtl else LayoutDirection.Ltr),
                LocalDensity provides Density(density.density,if(rtl)2f else 1f)) {
                MaterialTheme(colorScheme=if(rtl)darkColorScheme() else lightColorScheme()) {
                    NavDisplay(
                        backStack=nav,
                        onBack={pops++;nav.removeAt(nav.lastIndex)},
                        predictivePopTransformSpec={ event -> returningSheet(event,motion,rtl) },
                        entryProvider=entryProvider {
                            entry<Root> {
                                var filter by rememberSaveable { mutableIntStateOf(0) }
                                val state=rememberLazyListState()
                                Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                                    ChoiceTrack(labels,filter,true,motion) { filter=it }
                                    LazyColumn(Modifier.fillMaxSize().testTag("stream"),state=state) {
                                        items(if(filter==0) 64 else 32,key={it}) { i ->
                                            Box(Modifier.fillMaxWidth().height(84.dp).testTag("row"+i).clickable {
                                                opens++;nav.add(Page)
                                            }) { Text("Item "+(2*i+filter)) }
                                        }
                                    }
                                }
                            }
                            entry<Page> {
                                Box(Modifier.fillMaxSize().testTag("detail")
                                    .background(MaterialTheme.colorScheme.surface)) { Text("Detail") }
                            }
                        }
                    )
                }
            }
        }
        ui.onNodeWithText(labels[1]).performTouchInput { click() }.assertIsSelected()
        ui.onNodeWithTag("stream").performScrollToIndex(14)
        ui.waitForIdle()
        val row=ui.onNodeWithTag("row15")
        row.assertIsDisplayed().assertTextEquals("Item 31")
        val initial=row.fetchSemanticsNode().boundsInWindow
        row.performTouchInput { click() }
        val page=ui.onNodeWithTag("detail")
        page.assertIsDisplayed()
        val back=ui.activity.onBackPressedDispatcher
        val left=page.fetchSemanticsNode().positionInRoot.x
        fun dispatch(value:Float, start:Boolean=false) {
            val event=BackEventCompat(if(rtl)680f else 25f,250f,value,
                if(rtl) BackEventCompat.EDGE_RIGHT else BackEventCompat.EDGE_LEFT)
            ui.runOnUiThread {
                if(start) back.dispatchOnBackStarted(event) else back.dispatchOnBackProgressed(event)
            }
            ui.mainClock.advanceTimeBy(96)
            ui.waitForIdle()
        }
        if(Build.VERSION.SDK_INT>=35){
            dispatch(0f,true)
            dispatch(.50f)
            val shift=page.fetchSemanticsNode().positionInRoot.x-left
            println("HALF rtl="+rtl+" motion="+motion+" shift="+shift)
            if (motion) check(shift*(if(rtl)-1 else 1)>5f) { "Missing or reversed movement: "+shift }
            else check(abs(shift)<1.1f)
            ui.runOnUiThread { back.dispatchOnBackCancelled() }
            ui.mainClock.advanceTimeBy(600)
            ui.waitForIdle()
            page.assertIsDisplayed()
            check(pops==0 && opens==1 && abs(page.fetchSemanticsNode().positionInRoot.x-left)<1.1f)
            dispatch(0f,true)
            dispatch(.72f)
        }
        ui.runOnUiThread { back.onBackPressed() }
        ui.mainClock.advanceTimeBy(800)
        ui.waitForIdle()
        page.assertDoesNotExist()
        ui.onNodeWithText(labels[1]).assertIsSelected()
        row.assertIsDisplayed().assertTextEquals("Item 31")
        val restored=row.fetchSemanticsNode().boundsInWindow
        check(abs(initial.top-restored.top)<=1f && abs(initial.left-restored.left)<=1f)
        ui.runOnIdle { check(pops==1 && opens==1) }
        println("RETURN sdk="+Build.VERSION.SDK_INT+" deltaY="+(restored.top-initial.top)+" opens="+opens+" pops="+pops)
    }

    @Test fun forwardReturn()=runPath(false,true)
    @Test fun rtlEnlargedReturn()=runPath(true,true)
    @Test @Config(sdk=[35],qualifiers="w360dp-h760dp-xhdpi") fun reducedReturn()=runPath(true,false)

    @Test fun largeHeadingAndRail() {
        val names=listOf("الصفحة الرئيسية","البحث","المسح","الطلبات","ملفي الشخصي")
        ui.setContent {
            val density=LocalDensity.current
            var index by remember { mutableIntStateOf(2) }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl,
                LocalDensity provides Density(density.density,2f)) {
                MaterialTheme(colorScheme=darkColorScheme()) {
                    Column(Modifier.width(298.dp).safeDrawingPadding()) {
                        PhotoLead(ColorPainter(Color.Gray),238.dp,false,{0},"image",Modifier.testTag("lead")) {
                            Text("بحث في هذا المكان",Modifier.testTag("heading"),style=MaterialTheme.typography.headlineLarge)
                        }
                        StationBar(names.map { Waypoint(it,Icons.Rounded.Check) },index,false){index=it}
                    }
                }
            }
        }
        val bounds=ui.onNodeWithTag("lead").fetchSemanticsNode().boundsInRoot
        val title=ui.onNodeWithTag("heading").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val image=ui.onNodeWithTag("image").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        check(title.bottom<=bounds.bottom && title.top>=bounds.top && bounds.width==image.width && bounds.height==image.height)
        names.indices.forEach { i ->
            val tab=ui.onNodeWithText(names[i])
            tab.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val node=tab.fetchSemanticsNode()
            check(node.boundsInWindow.width+1>=node.size.width && node.boundsInWindow.height+1>=node.size.height)
            tab.performTouchInput { click() }.assertIsSelected()
            ui.onAllNodes(isSelected()).assertCountEquals(1)
            ui.onNodeWithTag("selected_waypoint").assertIsDisplayed()
        }
    }
}
