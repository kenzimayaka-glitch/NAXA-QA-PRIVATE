package qa.synthetic.services.visual
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.*
import org.junit.*

class ContrastTest {
  @get:Rule val rule=createAndroidComposeRule<Harness>()
  @Test fun sampleBackgroundAtTitleAndCount() {
    val keys=listOf("beaute","coiffure","couture","garage","nettoyage","parfumerie","photo_evenementiel","pressing","reparation")
    var selection by mutableStateOf(keys.first())
    var arabic by mutableStateOf(false)
    rule.setContent {
      CompositionLocalProvider(
        LocalDensity provides Density(LocalDensity.current.density,if(arabic)2f else 1f),
        LocalLayoutDirection provides if(arabic)LayoutDirection.Rtl else LayoutDirection.Ltr
      ){
        MaterialTheme(colorScheme=if(arabic)darkColorScheme() else lightColorScheme()){
          Viewport(selection,if(arabic)"ar" else "fr"){}
        }
      }
    }
    val card=rule.onNodeWithTag("home-task")
    var previous=listOf<Int>()
    for(rtl in listOf(false,true)) {
      for(profile in keys) {
        rule.runOnIdle { selection=profile; arabic=rtl }
        val title=if(rtl)"المواعيد" else "Agenda"
        val body=if(rtl)"مواعيد اليوم · 2" else "Rendez-vous du jour · 2"
        card.assertHasClickAction().assert(hasText(title)).assert(hasText(body))
        val box=card.fetchSemanticsNode().boundsInRoot
        val labels=listOf(title,body).map { rule.onNodeWithText(it,useUnmergedTree=true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot }
        var painted:ImageBitmap?=null
        rule.waitUntil(20000) {
          val image=card.captureToImage()
          val p=image.toPixelMap()
          val signature=(1..9).map { x -> p[x*image.width/10,image.height/10].toArgb() }
          if(signature.distinct().size>3 && signature!=previous) {
            previous=signature
            painted=image
            true
          } else false
        }
        val image=requireNotNull(painted)
        val pixels=image.toPixelMap()
        val inset=with(rule.density){10.dp.roundToPx()}
        var worst=21f
        for(label in labels){
          check(label.height>0 && label.top>=box.top && label.bottom<=box.bottom+1)
          for(i in 1..7){
            val y=(label.top-box.top+label.height*i/8).toInt()
            for(x in listOf(inset,image.width-inset-1)){
              val ratio=1.05f/(.05f+pixels[x,y].luminance())
              worst=minOf(worst,ratio)
            }
          }
        }
        check(worst>=4.5f) { "Low contrast: $profile $rtl $worst" }
        android.util.Log.i("VisualRatio","$profile rtl=$rtl min=$worst")
      }
    }
  }
}