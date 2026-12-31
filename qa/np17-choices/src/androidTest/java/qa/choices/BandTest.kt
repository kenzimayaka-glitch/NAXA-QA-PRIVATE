package qa.choices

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
import androidx.compose.ui.geometry.Offset
import org.junit.Rule
import org.junit.Test
import kotlin.math.*

class BandTest {
    @get:Rule val ui = createAndroidComposeRule<Host>()
    private val runner get()=InstrumentationRegistry.getInstrumentation()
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
        val service=automation
        SystemClock.sleep(750)
        val limit=SystemClock.uptimeMillis()+16000
        var diagnostic=""
        do {
            var node=a11yNode(service.rootInActiveWindow,label)
            while(node!=null && !node.isClickable) node=node.parent
            diagnostic="found="+(node!=null)+" clickable="+node?.isClickable+" focusable="+node?.isFocusable+" selected="+node?.isSelected
            if(node!=null && node.packageName=="qa.choices" && node.isEnabled && node.isFocusable) {
                if(!node.isAccessibilityFocused) node.performAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS)
                SystemClock.sleep(260)
                val focused=automation.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
                if(focused!=null && focused.isAccessibilityFocused && focused==node &&
                   a11yNode(focused,label)!=null) return
            }
            SystemClock.sleep(200)
        } while(SystemClock.uptimeMillis()<limit)
        error("missing Android accessibility focus "+diagnostic)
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
        val host=ui.activity
        ui.runOnUiThread {
            host.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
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
        val strip=ui.onNodeWithTag("viewport",useUnmergedTree=true)
        fun ready():Boolean=ui.runOnUiThread { host.hasWindowFocus() && host.window.decorView.isShown }
        val service=automation
        val options=requireNotNull(service.serviceInfo)
        options.flags=options.flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        service.serviceInfo=options
        var attempts=0
        while (!ready() && attempts++ < 6) {
            val root=automation.rootInActiveWindow
            val waiting=root?.findAccessibilityNodeInfosByViewId("android:id/aerr_wait")?.singleOrNull()
            val kind=when(root?.packageName?.toString()){
                "android" -> "system"
                "qa.choices" -> "host"
                "com.android.systemui" -> "ui"
                null -> "none"
                else -> "other"
            }
            mark(code+" waiting="+kind+" anr="+(waiting!=null))
            if (kind=="system" && waiting!=null && waiting.text?.toString()?.equals("Wait",ignoreCase=true)==true && waiting.isClickable && waiting.isVisibleToUser)
                waiting.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            SystemClock.sleep(1500)
        }
        check(ready()) { "Android activity did not gain focus" }
        check(strip.fetchSemanticsNode().boundsInWindow.width>0f)
        settle()
        val view=strip.fetchSemanticsNode()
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
            mark(code+" visible="+i+" soleRadio=1")
            a11y(expected[i])
        }
        fun step(i:Int,back:Boolean) {
            val before=ui.runOnIdle { selections.toList() }
            val towardRight=rtl!=back
            val low=(area.left+area.width*.1f).roundToInt()
            val high=(area.right-area.width*.1f).roundToInt()
            var swipes=0
            while(!full(i) && swipes<4) {
                strip.performTouchInput {
                    val from=Offset((if(towardRight)low else high)-area.left, center.y)
                    val to=Offset((if(towardRight)high else low)-area.left,center.y)
                    swipe(from,to,240L)
                }
                settle()
                swipes++
            }
            if(!back) check(swipes>0) {"missing edge gesture"}
            check(full(i)) {"target not reached"}
            check(ui.runOnIdle {selections.toList()}==before)
            val target=choice(i).assertIsDisplayed().assertIsEnabled().assertIsNotSelected()
            val p=target.fetchSemanticsNode().boundsInWindow.center
            val stripBounds=strip.fetchSemanticsNode().boundsInWindow
            strip.performTouchInput { click(p - stripBounds.topLeft) }
            settle()
            check(ui.runOnIdle {selections.toList()}==before+i) {"selection count or index"}
            mark(code+" tapped="+i+" swipes="+swipes)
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
