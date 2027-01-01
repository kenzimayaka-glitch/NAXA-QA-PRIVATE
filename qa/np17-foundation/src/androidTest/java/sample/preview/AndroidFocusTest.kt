package sample.preview

import android.graphics.Rect
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import cm.naxa.app.presentation.ChoiceTrack
import org.junit.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidFocusTest {
    @get:Rule val ui=createComposeRule()
    private var originalFlags: Int? = null

    @After fun restoreExploration() {
        val flagsBefore = originalFlags ?: return
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.serviceInfo = automation.serviceInfo.apply { flags = flagsBefore }
    }

    private fun exercise(rtl:Boolean,frStatus:Boolean=false) {
        val list=if(rtl) listOf("الكل","مقبول","تم الإرسال","مرفوض") else if(frStatus)listOf("Tous","Accepté","Envoyé","Refusé") else listOf("1 j","7 j","30 j","90 j","180 j","365 j")
        val origin=if(rtl || frStatus) 0 else 1
        val events=java.util.concurrent.CopyOnWriteArrayList<Int>()
        val bridge=InstrumentationRegistry.getInstrumentation().uiAutomation
        // Request touch exploration only on this instrumentation bridge. The
        // platform owns accessibility focus, not the Compose input focus API.
        val manager = InstrumentationRegistry.getInstrumentation().targetContext
            .getSystemService(AccessibilityManager::class.java)!!
        val before = bridge.serviceInfo
        originalFlags = before.flags
        val atStart = manager.isTouchExplorationEnabled
        bridge.serviceInfo = before.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE
        }
        val readyBy = SystemClock.elapsedRealtime() + 12000L
        while (!manager.isTouchExplorationEnabled && SystemClock.elapsedRealtime() < readyBy) {
            SystemClock.sleep(120)
        }
        Assert.assertTrue("Android touch exploration unavailable", manager.isTouchExplorationEnabled)
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().sendStatus(
            1,android.os.Bundle().apply { putString("exploration", "before=$atStart after=" + manager.isTouchExplorationEnabled) }
        )
        ui.setContent {
            val d=LocalDensity.current
            var current by remember { mutableIntStateOf(origin) }
            CompositionLocalProvider(
                LocalDensity provides Density(d.density,if(rtl)2f else 1f),
                LocalLayoutDirection provides if(rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                MaterialTheme {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(top=52.dp)) {
                        Box(Modifier.width(244.dp)) {
                            ChoiceTrack(list,current,true,!rtl) { events.add(it);current=it }
                        }
                    }
                }
            }
        }
        fun locate(n:AccessibilityNodeInfo?,label:String):AccessibilityNodeInfo? {
            if(n==null) return null
            if(n.text?.toString()==label) return n
            for(i in 0 until n.childCount) locate(n.getChild(i),label)?.let { return it }
            return null
        }
        // Read the node from the provider again after the asynchronous event.
        // Never refocus it after selection. Require the very same virtual child,
        // its translated name, focus and checked state on the current tree.
        fun target(label:String,stage:String,original:AccessibilityNodeInfo?=null):AccessibilityNodeInfo {
            val stop=SystemClock.elapsedRealtime()+12000
            var evidence="none"
            do {
                val n=locate(bridge.rootInActiveWindow,label)
                if(n!=null && n.refresh()) {
                    val same=original==null || n==original
                    val named=n.text?.toString()==label && n.isVisibleToUser && n.isEnabled
                    // AndroidComposeViewAccessibilityDelegateCompat exposes the click
                    // action only for an unselected radio button. Check BOTH states.
                    val action=n.actionList.any { it.id==AccessibilityNodeInfo.ACTION_CLICK }
                    val expected=stage=="after"
                    val correctActions=n.isCheckable && n.isChecked==expected &&
                        n.isClickable == !expected && action == !expected
                    val focused=n.isAccessibilityFocused
                    val selected=n.isSelected || n.isChecked
                    evidence="same=$same name=$named focus=$focused selected=$selected checkable=${n.isCheckable} tap=${n.isClickable} action=$action"
                    if(same && named && correctActions && (stage=="find" || focused) && (stage!="after" || selected)) return n
                }
                SystemClock.sleep(180)
            } while(SystemClock.elapsedRealtime()<stop)
            error("$stage index ${list.indexOf(label)} $evidence")
        }
        ui.waitForIdle()
        for(i in listOf(list.lastIndex,origin)) {
            val name=list[i]
            ui.onNodeWithText(name).performScrollTo().assertIsDisplayed()
            ui.waitForIdle()
            val node=target(name,"find")
            Assert.assertTrue("focus action after exploration (was $atStart) index $i",node.isAccessibilityFocused || node.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
            Assert.assertTrue("click",target(name,"before",node).performAction(AccessibilityNodeInfo.ACTION_CLICK))
            ui.waitUntil(15000) { events.lastOrNull()==i }
            ui.waitForIdle()
            ui.onNodeWithText(name).assertIsSelected().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            val active=target(name,"after",node)
            Assert.assertTrue("accessibility focus retained",active.isAccessibilityFocused)
            val rect=Rect()
            active.getBoundsInScreen(rect)
            Assert.assertTrue("touch area "+rect,rect.width()>=48 && rect.height()>=48 && rect.left>=0 && rect.right<=320)
            Assert.assertTrue("selection",active.isSelected || active.isChecked)
        }
        ui.runOnIdle { Assert.assertEquals(listOf(list.lastIndex,origin),events) }
    }
    @Test fun statusViaAndroidFr() = exercise(false,true)
    @Test fun periodViaAndroid() = exercise(false)
    @Test fun statusViaAndroidRtl() = exercise(true)
}
