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

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.view.KeyEvent
import androidx.activity.enableEdgeToEdge
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.os.Bundle
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalFocusManager

@Serializable data object SurfacePage : NavKey

@RunWith(AndroidJUnit4::class)
class NativeContinuityTest {
    @get:Rule val ui=createAndroidComposeRule<ComponentActivity>()
    private fun record(text:String) {
        InstrumentationRegistry.getInstrumentation().sendStatus(1,Bundle().apply { putString("measure",text) })
    }
    private fun prepareOwnWindow() {
        val host=ui.activity
        ui.runOnUiThread {
            host.enableEdgeToEdge()
            host.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        ui.waitUntil(45000) { ui.runOnUiThread {host.hasWindowFocus()} }
        record("WINDOW sdk="+Build.VERSION.SDK_INT+" ownFocus=true")
    }
    private fun runPath(rtl:Boolean, motion:Boolean) {
        prepareOwnWindow()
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
                                                opens++;nav.add(SurfacePage)
                                            }) { Text("Item "+(2*i+filter)) }
                                        }
                                    }
                                }
                            }
                            entry<SurfacePage> {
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
            record("HALF rtl="+rtl+" motion="+motion+" shift="+shift)
            if (motion) check(shift*(if(rtl)-1 else 1)>5f) { "Missing or reversed movement: "+shift }
            else check(abs(shift)<1.1f)
            ui.runOnUiThread { back.dispatchOnBackCancelled() }
            ui.mainClock.advanceTimeBy(600)
            ui.waitForIdle()
            page.assertIsDisplayed()
            check(pops==0 && opens==1 && abs(page.fetchSemanticsNode().positionInRoot.x-left)<1.1f)
            record("CANCEL returnedToDetail=true pops="+pops)
        }
        val activity=ui.activity
        if (Build.VERSION.SDK_INT>=35) {
            // A system key starts a fresh sequence. No pending simulated start.
            check(ui.runOnUiThread { activity.hasWindowFocus() &&
                androidx.core.view.ViewCompat.getRootWindowInsets(activity.window.decorView)
                    ?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime())==false })
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        } else {
            // No system injection. Dispatch only within the test activity.
            ui.runOnUiThread {
                check(activity.hasWindowFocus())
                val t=android.os.SystemClock.uptimeMillis()
                val down=activity.dispatchKeyEvent(KeyEvent(t,t,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_BACK,0))
                val up=activity.dispatchKeyEvent(KeyEvent(t,t+1,KeyEvent.ACTION_UP,KeyEvent.KEYCODE_BACK,0))
                check(down && up)
            }
        }
        ui.waitUntil(35000) { ui.onAllNodesWithTag("detail").fetchSemanticsNodes().isEmpty() }
        ui.mainClock.advanceTimeBy(800)
        ui.waitForIdle()
        page.assertDoesNotExist()
        ui.onNodeWithText(labels[1]).assertIsSelected()
        row.assertIsDisplayed().assertTextEquals("Item 31")
        val restored=row.fetchSemanticsNode().boundsInWindow
        check(abs(initial.top-restored.top)<=1f && abs(initial.left-restored.left)<=1f)
        ui.runOnIdle { check(pops==1 && opens==1) }
        record("RETURN sdk="+Build.VERSION.SDK_INT+" deltaY="+(restored.top-initial.top)+" opens="+opens+" pops="+pops)
    }


    @Test fun motionThenSystemBack() = runPath(true,true)

    @Test fun longDocumentAndInput() {
        prepareOwnWindow()
        val next=mutableIntStateOf(0)
        val seen=mutableStateOf("")
        ui.setContent {
            val d=LocalDensity.current
            val state=rememberScrollState()
            val focus=LocalFocusManager.current
            CompositionLocalProvider(LocalDensity provides Density(d.density,2f)) {
                MaterialTheme {
                    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().testTag("content")
                        .verticalScroll(state)) {
                        PhotoLead(ColorPainter(Color.DarkGray),192.dp,false,{state.value},"image") {
                            Text("Repères de lecture",Modifier.testTag("heading"))
                        }
                        repeat(22) { Text("Section "+(it+1),Modifier.fillMaxWidth().padding(vertical=12.dp)) }
                        TextField(seen.value,{seen.value=it},Modifier.fillMaxWidth().testTag("editor"),
                            singleLine=true,label={Text("Note")})
                        Button({next.intValue++;focus.clearFocus()},Modifier.fillMaxWidth()
                            .heightIn(min=52.dp).testTag("finish")) { Text("Terminer") }
                    }
                }
            }
        }
        fun keyboard():Boolean=ui.runOnUiThread {
            androidx.core.view.ViewCompat.getRootWindowInsets(ui.activity.window.decorView)
                ?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime())==true
        }
        ui.onNodeWithTag("heading").assertIsDisplayed()
        ui.onNodeWithTag("finish").assertIsNotDisplayed()
        val input=ui.onNodeWithTag("editor")
        input.performScrollTo().assertIsDisplayed().performTouchInput { click() }
        input.assertIsFocused()
        val host=ui.activity
        ui.runOnUiThread {
            check(host.hasWindowFocus())
            val editor=checkNotNull(host.currentFocus)
            val ime=checkNotNull(host.getSystemService(InputMethodManager::class.java))
            record("EDITOR sdk="+Build.VERSION.SDK_INT+" requested="+ime.showSoftInput(editor,InputMethodManager.SHOW_IMPLICIT))
        }
        ui.waitUntil(60000){ keyboard() }
        input.performTextInput("abc")
        val last=ui.onNodeWithTag("finish")
        // Observe completed IME layout before issuing the user's upward swipe.
        val body=ui.onNodeWithTag("content")
        fun limit()=ui.runOnUiThread {
            val view=host.window.decorView
            val ime=androidx.core.view.ViewCompat.getRootWindowInsets(view)!!
                .getInsets(androidx.core.view.WindowInsetsCompat.Type.ime()).bottom
            view.height-ime
        }
        var recent=0
        var stable=0
        ui.waitUntil(30000) {
            val current=limit()
            stable=if(current==recent && keyboard())stable+1 else 0
            recent=current
            stable>=6
        }
        val area=body.fetchSemanticsNode().boundsInWindow
        val before=last.fetchSemanticsNode().positionInRoot.y
        ui.runOnUiThread {
            val view=host.window.decorView
            val frame=android.graphics.Rect()
            view.getWindowVisibleDisplayFrame(frame)
            record("FRAME height="+view.height+" visible="+frame.top+".."+frame.bottom)
        }
        record("LAYOUT viewport="+area.top+".."+area.bottom+" imeTop="+limit()+" targetY="+before)
        check(area.height>96 && keyboard())
        body.performTouchInput {
            val startY=minOf(height.toFloat(),recent-area.top)-14f
            check(startY>74f)
            swipe(androidx.compose.ui.geometry.Offset(width*.23f,startY),
                androidx.compose.ui.geometry.Offset(width*.23f,12f),260L)
        }
        ui.mainClock.advanceTimeBy(900)
        ui.waitForIdle()
        record("SWIPE targetY="+last.fetchSemanticsNode().positionInRoot.y+" keyboard="+keyboard())
        last.assertIsDisplayed().assertIsEnabled().assertHeightIsAtLeast(48.dp)
        val n=last.fetchSemanticsNode()
        val b=n.boundsInWindow
        check(b.width+1>=n.size.width && b.height+1>=n.size.height)
        val lower=ui.runOnUiThread {
            val view=ui.activity.window.decorView
            val bounds=androidx.core.view.ViewCompat.getRootWindowInsets(view)!!
            view.height-bounds.getInsets(androidx.core.view.WindowInsetsCompat.Type.ime()).bottom
        }
        record("BOUNDS sdk="+Build.VERSION.SDK_INT+" imeTop="+lower+" bottom="+b.bottom+" height="+b.height)
        check(keyboard() && b.bottom<=lower+1 && next.intValue==0)
        last.performTouchInput { click() }
        ui.waitForIdle()
        check(next.intValue==1 && seen.value=="abc")
        record("FORM sdk="+Build.VERSION.SDK_INT+" imeTop="+lower+" bottom="+b.bottom+" clicks="+next.intValue)
    }
}
