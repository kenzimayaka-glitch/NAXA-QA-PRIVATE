package qa.synthetic.services.visual
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

// An inert rendering signal only. There is no user, permission, PIN or credential here.
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk=[35],qualifiers="w360dp-h740dp-xhdpi")
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class ResumeTest {
    @get:Rule val rule = createAndroidComposeRule<Harness>()
    @Test fun pendingDisplayIsDeliveredOnceOnResume() {
        val scenario = rule.activityRule.scenario
        val delivered = AtomicInteger()
        val response = CompletableDeferred<Unit>()
        scenario.onActivity { a ->
            val accessLifecycle = a.lifecycle
            a.lifecycleScope.launch {
                response.await()
                accessLifecycle.withResumed { }
                check(accessLifecycle.currentState == Lifecycle.State.RESUMED)
                delivered.incrementAndGet()
            }
        }
        scenario.moveToState(Lifecycle.State.CREATED)
        response.complete(Unit)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        check(delivered.get() == 0)
        scenario.moveToState(Lifecycle.State.RESUMED)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        check(delivered.get() == 1)
        scenario.moveToState(Lifecycle.State.CREATED).moveToState(Lifecycle.State.RESUMED)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        check(delivered.get() == 1)
    }
    @Test fun oldScreenDoesNotReceiveLateDisplay() {
        val scenario = rule.activityRule.scenario
        val delivered = AtomicInteger()
        val response = CompletableDeferred<Unit>()
        scenario.onActivity { a ->
            val accessLifecycle = a.lifecycle
            a.lifecycleScope.launch {
                response.await()
                accessLifecycle.withResumed { }
                delivered.incrementAndGet()
            }
        }
        scenario.recreate()
        response.complete(Unit)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        check(delivered.get() == 0)
    }
}
