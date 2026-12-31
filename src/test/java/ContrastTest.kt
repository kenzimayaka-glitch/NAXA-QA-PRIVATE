package qa.synthetic.services.visual
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.*
import org.junit.*

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk=[35],qualifiers="w360dp-h740dp-xhdpi")
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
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

    for(rtl in if(android.os.Build.VERSION.SDK_INT==26) listOf(true) else listOf(false,true)) {
      for(profile in keys) {
        rule.runOnIdle { selection=profile; arabic=rtl }
        val title=if(rtl)"المواعيد" else "Agenda"
        val body=if(rtl)"مواعيد اليوم · 2" else "Rendez-vous du jour · 2"
        card.assertHasClickAction().assert(hasText(title)).assert(hasText(body))
        val box=card.fetchSemanticsNode().boundsInRoot
        val labels=listOf(title,body).map { rule.onNodeWithText(it,useUnmergedTree=true).assertIsDisplayed().fetchSemanticsNode().boundsInRoot }
        val mark=rule.onNodeWithText("NAXA Services",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
        val padding=with(rule.density){12.dp.roundToPx()}
        val fade=with(rule.density){18.dp.toPx()}
        val origin=(mark.top-box.top-padding).coerceAtLeast(0f)
        val ref=requireNotNull(rule.activity.assets.open(commercialPhotoPaths(profile).first()).use { android.graphics.BitmapFactory.decodeStream(it) })
        var painted:ImageBitmap?=null
        var first=true
        rule.waitUntil(30000) {
          val image=card.drawMounted(rule)
          val p=image.toPixelMap()
          // Three clean, horizontal sample bands above all text. Require colour
          // variation within each row and a match against this exact decoded photo.
          val scale=1.08f*maxOf(image.width/ref.width.toFloat(),image.height/ref.height.toFloat())
          var error=0.0
          var n=0
          var valid=true
          for (y in listOf(padding/2,2*padding/3,5*padding/6)) {
            val colors=mutableSetOf<Int>()
            val gain=(175.0/255)*(1-90.0/255*((y+.5f-origin)/fade).coerceIn(0f,1f))
            for(i in 3..27) {
              val x=i*image.width/30
              val sx=((x+.5f-image.width/2f)/scale+ref.width/2f).toInt()
              val sy=((y+.5f-image.height/2f)/scale+ref.height/2f).toInt()
              val rgb=ref.getPixel(sx,sy)
              val got=p[x,y].toArgb()
              colors.add(got)
              for(shift in listOf(0,8,16)){
                  error+=kotlin.math.abs(((got ushr shift) and 255)-gain*((rgb ushr shift) and 255))
                  n++
              }
            }
            if(colors.size<6)valid=false
          }
          if(first){println("first card profile=$profile error="+(error/n)+" varied="+valid); first=false}
          if(valid && error/n<16.0){
            painted=image
            true
          } else false
        }
        ref.recycle()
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
        println("$profile rtl=$rtl min=$worst")
      }
    }
  }
}