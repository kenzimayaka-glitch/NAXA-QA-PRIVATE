package qa.choices

import android.app.UiAutomation
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.*
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.Rule
import org.junit.Test
import kotlin.math.*

class BandTest {
    @get:Rule val ui = createAndroidComposeRule<Host>()
    private val runner get()=InstrumentationRegistry.getInstrumentation()
    private val device get()=UiDevice.getInstance(runner)
    private val automation get()=runner.uiAutomation
    private val radio=SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
    private fun mark(s:String) { Log.i("BandProof",s) }
    private fun settle() {
        ui.waitForIdle()
        SystemClock.sleep(650)
        ui.waitForIdle()
    }
    private fun a11yNode(start:AccessibilityNodeInfo?,label:String):AccessibilityNodeInfo? {
        if(start==null || !start.isVisibleToUser) return null
        if(start.text?.toString()==label || start.contentDescription?.toString()==label) return start
        for(i in 0 until start.childCount) a11yNode(start.getChild(i),label)?.let { return it }
        return null
    }
    private fun a11y(label:String) {
        val limit=SystemClock.uptimeMillis()+5000
        do {
            var node=a11yNode(automation.rootInActiveWindow,label)
            while(node!=null && !node.isClickable) node=node.parent
            if(node!=null && node.packageName=="qa.choices" && node.isEnabled && node.isFocusable) {
                if(!node.isAccessibilityFocused) node.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)
                SystemClock.sleep(260)
                val focused=automation.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
                if(focused!=null && focused.isAccessibilityFocused && focused==node &&
                   a11yNode(focused,label)!=null) return
            }
            SystemClock.sleep(200)
        } while(SystemClock.uptimeMillis()<limit)
        error("missing Android accessibility focus")
    }
    private fun exercise(code:String,rtl:Boolean,periods:Boolean) {
        check(Build.VERSION.SDK_INT==35 && ui.activity.packageName=="qa.choices")
        val lang=if(rtl)"ar" else "fr"
        val input=if(periods) listOf("1 j","7 j","30 j","90 j","180 j","365 j")
            else listOf("Tous","Accepté","Transmis","Refusé")
        val expected=if(rtl) listOf("الكل","مقبول","تم الإرسال","مرفوض") else input
        val start=if(periods)1 else 0
        val last=input.lastIndex
        val selections=mutableListOf<Int>()
        val current=mutableIntStateOf(start)
        val direction=if(rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        ui.setContent {
            CompositionLocalProvider(StoreLocale provides lang,LocalLayoutDirection provides direction) {
                MaterialTheme(colorScheme=if(rtl)darkColorScheme() else lightColorScheme()) {
                    Surface(Modifier.fillMaxSize()) {
                        Box(contentAlignment=Alignment.Center) {
                            Box(Modifier.width(244.dp).testTag("viewport")) {
                                val captions=if(periods)input else input.map { workText(it) }
                                WorkChoices(captions,current.intValue) {
                                    selections.add(it)
                                    current.intValue=it
                                }
                            }
                        }
                    }
                }
            }
        }
        settle()
        val view=ui.onNodeWithTag("viewport",useUnmergedTree=true).fetchSemanticsNode()
        val scale=view.layoutInfo.density.fontScale
        val density=view.layoutInfo.density.density
        check(abs(scale-(if(rtl)2f else 1f))<0.02f)
        check(view.layoutInfo.layoutDirection==direction)
        val area=view.boundsInWindow
        check(abs(area.width/density-244)<1f)
        fun choice(i:Int)=ui.onNode(radio and hasText(expected[i]))
        fun full(i:Int):Boolean {
            val n=choice(i).fetchSemanticsNode()
            val b=n.boundsInWindow
            return b.width+1>=n.size.width && b.height+1>=n.size.height &&
                b.width+1>=48*density && b.height+1>=48*density &&
                b.left>=area.left-1 && b.right<=area.right+1 &&
                b.top>=area.top-1 && b.bottom<=area.bottom+1
        }
        fun assertTarget(i:Int) {
            choice(i).assertIsEnabled().assertIsDisplayed().assertIsSelected()
            check(full(i)) {"selection not fully visible"}
            ui.onAllNodes(radio and isSelected()).assertCountEquals(1)
            a11y(expected[i])
        }
        fun step(i:Int,back:Boolean) {
            val before=ui.runOnIdle { selections.toList() }
            val towardRight=rtl!=back
            val low=(area.left+area.width*.1f).roundToInt()
            val high=(area.right-area.width*.1f).roundToInt()
            val y=area.center.y.roundToInt()
            var swipes=0
            while(!full(i) && swipes<4) {
                check(device.swipe(if(towardRight)low else high,y,if(towardRight)high else low,y,18))
                settle()
                swipes++
            }
            if(!back) check(swipes>0) {"missing edge gesture"}
            check(full(i)) {"target not reached"}
            check(ui.runOnIdle {selections.toList()}==before)
            val target=choice(i).assertIsDisplayed().assertIsEnabled().assertIsNotSelected()
            val p=target.fetchSemanticsNode().boundsInWindow.center
            check(device.click(p.x.roundToInt(),p.y.roundToInt()))
            settle()
            check(ui.runOnIdle {selections.toList()}==before+i) {"selection count or index"}
            assertTarget(i)
            val b=choice(i).fetchSemanticsNode().boundsInWindow
            mark(code+" index="+i+" swipes="+swipes+" touch=1 focus=accessibility selected=1 widthPx="+b.width.roundToInt()+" heightPx="+b.height.roundToInt()+" density="+density+" x="+b.left.roundToInt()+".."+b.right.roundToInt())
        }
        mark(code+" sdk=35 scale="+scale+" rtl="+rtl+" viewport="+area.left.roundToInt()+".."+area.right.roundToInt())
        choice(start).assertIsSelected()
        check(!full(last)) {"test requires clipped or offscreen edge"}
        step(last,false)
        step(start,true)
        check(ui.runOnIdle {selections.toList()}==listOf(last,start))
        mark(code+" PASS callbacks=2 return=1")
    }
    @Test fun statusFr()=exercise("UI2_FR",false,false)
    @Test fun statusAr()=exercise("UI2_AR",true,false)
    @Test fun periodFr()=exercise("UI3_FR",false,true)
}
