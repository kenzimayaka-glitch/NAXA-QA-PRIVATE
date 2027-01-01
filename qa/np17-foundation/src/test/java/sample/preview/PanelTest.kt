package sample.preview

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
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
import java.time.LocalDate
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[26,35], qualifiers="w360dp-h760dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PanelTest {
    @get:Rule val ui=createComposeRule()
    @Test fun narrowLabels() {
        val points=listOf("Overview","Appointments","References","History","Preferences").map { Waypoint(it,Icons.Rounded.Check) }
        val events=mutableListOf<Int>()
        ui.setContent {
            val d=LocalDensity.current
            var current by remember { mutableIntStateOf(3) }
            CompositionLocalProvider(LocalDensity provides Density(d.density,1.3f)) {
                MaterialTheme {
                    Box(Modifier.width(320.dp)) {
                        StationBar(points,current,true){ current=it;events.add(it) }
                    }
                }
            }
        }
        points.forEachIndexed { i,item ->
            val tab=ui.onNodeWithText(item.label)
            tab.assertIsDisplayed().assertHasClickAction().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                .performTouchInput { click() }.assertIsSelected()
            ui.onAllNodes(isSelected()).assertCountEquals(1)
            ui.onAllNodesWithTag("selected_waypoint").fetchSemanticsNodes().forEach { node ->
                Assert.assertTrue(node.boundsInWindow.width+1 >= node.size.width)
            }
        }
        ui.runOnIdle { Assert.assertEquals(points.indices.toList(),events) }
    }
    private fun compare(rtl:Boolean) {
        val event=mutableListOf<Int>()
        val day=LocalDate.of(2024,2,1)
        val rows=listOf(day to 0L,day.plusDays(2) to null,day.plusDays(28) to 91L)
        val locale=if(rtl) Locale.forLanguageTag("ar") else Locale.FRANCE
        ui.setContent {
            var active by remember { mutableIntStateOf(0) }
            val d=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density,if(rtl)2f else 1f),
                LocalLayoutDirection provides if(rtl)LayoutDirection.Rtl else LayoutDirection.Ltr) {
                MaterialTheme(colorScheme=if(rtl)darkColorScheme() else lightColorScheme()) {
                    Column(Modifier.width(320.dp)) {
                        ReadingCalendar(rows,active,locale,!rtl,{ stamp,n -> stamp.toString()+" / "+(n?.toString()?:"?") }) {
                            event.add(it); active=it
                        }
                    }
                }
            }
        }
        ui.onAllNodes(hasClickAction()).assertCountEquals(3)
        ui.onNodeWithContentDescription("2024-02-01 / 0").assertIsSelected()
        for(i in listOf(1,2,0)) {
            val row=rows[i]
            val tag=row.first.toString()+" / "+(row.second?.toString()?:"?")
            val target=ui.onNodeWithContentDescription(tag)
            target.performScrollTo().assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            target.performTouchInput { click() }.assertIsSelected()
            ui.onAllNodes(isSelected()).assertCountEquals(1)
        }
        ui.runOnIdle { Assert.assertEquals(listOf(1,2,0),event) }
    }
    @Test fun sparseDates()=compare(false)
    @Test fun sparseDatesRtl()=compare(true)
}
