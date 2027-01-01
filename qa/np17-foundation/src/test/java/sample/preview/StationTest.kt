package sample.preview

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.*
import cm.naxa.app.presentation.*
import org.junit.*
import org.robolectric.RobolectricTestRunner
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[26,35], qualifiers="w360dp-h760dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StationTest {
    @get:Rule val ui=createComposeRule()

    @Test fun locationIsIndependentOfMiddleAction() {
        val points=(1..5).map { Waypoint("Test $it",Icons.Rounded.Check) }
        val events=mutableListOf<Int>()
        ui.setContent {
            var active by remember { mutableIntStateOf(0) }
            MaterialTheme { StationBar(points,active,true){ active=it; events.add(it) } }
        }
        ui.onNodeWithTag("workspace_tab_2").assertIsNotSelected().performTouchInput { click() }
        ui.onNodeWithTag("workspace_tab_2").assertIsSelected()
        ui.onNodeWithTag("workspace_tab_4").performTouchInput { click() }
        ui.onNodeWithTag("workspace_tab_4").assertIsSelected()
        ui.onNodeWithTag("workspace_tab_2").assertIsNotSelected()
        ui.runOnIdle { Assert.assertEquals(listOf(2,4),events) }
    }

    private fun track(rtl:Boolean) {
        val events=mutableListOf<Int>()
        val options=if(rtl) listOf("الكل","مقبول","تم الإرسال","مرفوض") else listOf("1 j","7 j","30 j","90 j","180 j","365 j")
        val first=if(rtl)0 else 1
        ui.setContent {
            val density=LocalDensity.current
            var current by remember { mutableIntStateOf(first) }
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, if(rtl) 2f else 1f),
                LocalLayoutDirection provides if(rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                MaterialTheme {
                    Box(Modifier.width(244.dp).testTag("strip")) {
                        ChoiceTrack(options,current,true,!rtl) { events.add(it);current=it }
                    }
                }
            }
        }
        fun verify(i:Int) {
            val check=ui.onNodeWithText(options[i]).assertIsDisplayed().assertIsSelected().assertHasClickAction()
            check.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            val b=check.fetchSemanticsNode()
            Assert.assertTrue(b.boundsInWindow.width+1>=b.size.width)
            ui.onAllNodes(isSelected()).assertCountEquals(1)
        }
        verify(first)
        for(i in listOf(options.lastIndex,first)) {
            val forward=i!=first
            ui.onNodeWithTag("strip").performTouchInput { if(forward!=rtl) swipeLeft() else swipeRight() }
            ui.waitForIdle()
            ui.onNodeWithText(options[i]).assertIsDisplayed().performTouchInput { click() }
            verify(i)
        }
        ui.runOnIdle { Assert.assertEquals(listOf(options.lastIndex,first),events) }
    }
    @Test fun periodReturn()=track(false)
    @Test fun largeRtlReturn()=track(true)
}
