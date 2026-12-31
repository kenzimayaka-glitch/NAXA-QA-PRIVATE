package qa.synthetic.services.visual
import android.content.Intent
import android.content.res.Configuration
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.*
import org.junit.*
import java.util.Locale
import kotlin.math.*

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk=[35],qualifiers="w360dp-h740dp-xhdpi")
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class VisualTest {
 @get:Rule val rule = createAndroidComposeRule<Harness>()
 private val keys = listOf("beaute","coiffure","couture","garage","nettoyage","parfumerie","photo_evenementiel","pressing","reparation")
 @Test fun labels() {
    val ctx=rule.activity
    val pm=ctx.packageManager
    val act=pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(ctx.packageName),0).single()
    check(act.loadLabel(pm).toString()=="NAXA Services")
    check(pm.getApplicationLabel(ctx.applicationInfo).toString()=="NAXA Services")
    for(tag in listOf("fr","en","ar","ff-CM")){
        val config=Configuration(ctx.resources.configuration).apply {setLocale(Locale.forLanguageTag(tag))}
        check(ctx.createConfigurationContext(config).getString(R.string.app_name)=="NAXA Services")
    }
 }
 @Test fun coversAndSwitches() {
    var key by mutableStateOf(keys.first())
    rule.setContent { BusinessPhotoBackdrop(activity=key,modifier=Modifier.fillMaxWidth().height(150.dp)) }
    val node=rule.onNodeWithTag("business-photo-backdrop",true)
    for(k in keys){
        val p=commercialPhotoPaths(k).first()
        check(p=="media/$k.webp")
        val expected=requireNotNull(rule.activity.assets.open(p).use { BitmapFactory.decodeStream(it) })
        check(expected.width==1672 && expected.height==941)
        rule.runOnIdle { key=k }
        node.assertIsDisplayed().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
        var first=true
        rule.waitUntil(10000) {
            val img=node.drawMounted(rule)
            val map=img.toPixelMap()
            val s=max(img.width/1672f,img.height/941f)
            var delta=0.0
            for(i in 1..9)for(j in 1..7) {
                val x=img.width*i/10; val y=img.height*j/8
                val src=expected.getPixel(((x-img.width*.5f+.5f)/s+836).toInt(),((y-img.height*.5f+.5f)/s+470.5f).toInt())
                val got=map[x,y].toArgb()
                for(sh in listOf(0,8,16)) delta+=abs(((got ushr sh) and 255)-((src ushr sh) and 255)*175.0/255)
            }
            if(first) {println("first preview profile=$k error="+(delta/(63*3))+" center="+map[img.width/2,img.height/2].toArgb()); first=false}
            delta/(63*3)<14
        }
        expected.recycle()
    }
 }
 @Test fun motionAndAction() {
    interruptedScroll()
    var taps=0
    rule.setContent { MaterialTheme { Viewport("garage","fr"){taps++} } }
    val list=rule.onNodeWithTag("list")
    val card=rule.onNodeWithTag("home-task")
    card.assertHasClickAction().assertIsDisplayed().assertHeightIsAtLeast(48.dp)
    list.performTouchInput { down(center); moveBy(Offset(0f,-height*0.08f),60); cancel() }
    rule.waitForIdle()
    rule.runOnIdle { check(taps==0) }
    list.performTouchInput { swipe(center,center+Offset(0f,height*.1f),450) }
    card.assertIsDisplayed().performClick()
    rule.runOnIdle { check(taps==1) }
 }
 @Test fun rtlLargeDark() {
   rule.setContent {
     CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,2f), LocalLayoutDirection provides LayoutDirection.Rtl){
       MaterialTheme(colorScheme=darkColorScheme()) { Viewport("coiffure","ar"){} }
     }
   }
   rule.onNodeWithTag("home-task").assertHasClickAction().assertHeightIsAtLeast(48.dp)
   rule.onNodeWithText("المواعيد",useUnmergedTree=true).assertIsDisplayed()
   rule.onNodeWithTag("business-photo-backdrop",true).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
 }
}
