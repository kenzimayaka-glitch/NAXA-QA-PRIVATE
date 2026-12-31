package cm.naxa.bootik
import android.util.Log
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
class OverlayJourney18Test {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    private val device=InstrumentationRegistry.getInstrumentation()
    private val sdk=android.os.Build.VERSION.SDK_INT
    @Test fun installedName(){
        val ctx=device.targetContext
        val pm=ctx.packageManager
        val pkg="cm.naxa.bootik"
        assertEquals(pkg,ctx.packageName)
        val intent=android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER).setPackage(pkg)
        val launch=pm.queryIntentActivities(intent,0).single()
        val app=pm.getApplicationInfo(pkg,0)
        val activity=launch.activityInfo
        val actual=checkNotNull(pm.getLaunchIntentForPackage(pkg)).component
        assertEquals(pkg+".MainActivity",activity.name)
        assertEquals(activity.name,actual?.className)
        val labels=listOf(app.loadLabel(pm),activity.loadLabel(pm),launch.loadLabel(pm)).map{it.toString()}
        Log.i("Refonte17","TARGET installed $sdk $pkg "+activity.name+" app/launcher="+labels.joinToString("|"))
        var ok=labels.all{it=="BootiK"}
        for(code in listOf("fr","en","ar")){
            val cfg=android.content.res.Configuration(ctx.resources.configuration)
            cfg.setLocale(java.util.Locale.forLanguageTag(code))
            val local=ctx.createConfigurationContext(cfg)
            fun resolved(info:android.content.pm.PackageItemInfo):String =
                info.nonLocalizedLabel?.toString() ?: local.getText(if(info.labelRes!=0)info.labelRes else app.labelRes).toString()
            val name=resolved(app)
            val home=launch.nonLocalizedLabel?.toString() ?: if(launch.labelRes!=0)local.getText(launch.labelRes).toString() else resolved(activity)
            Log.i("Refonte17","TARGET label $sdk $code app=[$name] activity=[${resolved(activity)}] launcher=[$home]")
            ok=ok && name=="BootiK" && home=="BootiK" && resolved(activity)=="BootiK"
        }
        check(ok){"Unexpected installed label"}
    }

    private val epoch=mutableIntStateOf(0)
    private val api=BootikApi()
    private var user=BootikSession()
    private var site="a"
    private var locale="fr"
    private var opened=0
    private var state=BootikContextSelection()
    private fun show(){
        rule.setContent {
            key(epoch.intValue){
                val actor=user
                val location=site
                val model=state
                var next by remember{mutableStateOf(false)}
                val ar=locale=="ar"
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density,2f),
                    LocalBootikArabic provides ar,LocalBootikEnglish provides (locale=="en"),
                    LocalLayoutDirection provides if(ar)LayoutDirection.Rtl else LayoutDirection.Ltr){
                    androidx.compose.material3.MaterialTheme(colorScheme=if(ar)androidx.compose.material3.darkColorScheme() else androidx.compose.material3.lightColorScheme()){
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)){
                            if(!next)OpenBusinessAtEntry(api,actor,location,model,{opened++;next=true},{error("unexpected exit")})
                            else BootikOrganizationMode(api,actor,location,false,{error("unexpected route")},{error("unexpected site")})
                        }
                    }
                }
            }
        }
    }
    private fun again(location:String="a",language:String="fr",sample:String="all",actor:BootikSession=BootikSession()){
        rule.runOnIdle {
            site=location
            locale=language
            api.mode=sample
            user=actor
            state=BootikContextSelection()
            epoch.intValue++
        }
        rule.waitForIdle()
    }
    private fun see(m:SemanticsMatcher):SemanticsNodeInteraction{
        rule.waitUntil(15000){rule.onAllNodes(m).fetchSemanticsNodes().size==1}
        return rule.onNode(m).performScrollTo().assertIsDisplayed()
    }
    private val dist=hasText("Dépôt B",substring=true) and hasClickAction()
    private val retail=hasText("Atelier A",substring=true) and hasClickAction()
    private val confirm=hasTestTag("entry-open")
    private val solo=hasText("Je travaille seul")
    @Test fun entryThenSolo(){
        show()
        val modes=device.targetContext.getSharedPreferences("bootik_organization_mode",0)
        val pref=device.targetContext.getSharedPreferences("bootik_entry",0)
        see(retail).assertIsNotSelected()
        see(confirm).assertIsNotEnabled()
        see(dist).performClick().assertIsSelected()
        assertEquals("",state.activity)
        assertTrue(pref.all.isEmpty())
        assertEquals(0,opened)
        rule.onNode(solo).assertDoesNotExist()
        see(confirm).assertIsEnabled().performClick()
        see(solo and hasClickAction()).assertIsNotSelected()
        assertEquals("d",state.activity)
        assertEquals(1,opened)
        assertFalse(modes.contains("demo:sample"))
        val before=pref.all.toMap()
        assertEquals(1,before.size)
        see(solo and hasClickAction()).performClick()
        see(hasText("Modifier le mode"))
        assertEquals("solo",modes.getString("demo:sample",null))
        assertEquals(before,pref.all)
        again(language="en")
        see(hasText("Change work mode"))
        see(hasText("I work on my own"))
        assertEquals(2,api.reads)
        assertEquals("d",state.activity)
        again(location="b",language="ar")
        val offered=see(dist).assertIsNotSelected()
        assertEquals(LayoutDirection.Rtl,offered.fetchSemanticsNode().layoutInfo.layoutDirection)
        see(confirm).assertIsNotEnabled()
        again(sample="removed")
        see(retail).assertIsNotSelected()
        rule.onNode(dist).assertDoesNotExist()
        see(confirm).assertIsNotEnabled()
        assertEquals(2,opened)
        assertEquals("",state.activity)
        assertEquals("solo",modes.getString("demo:sample",null))
        see(hasTestTag("entry-skip")).performClick()
        see(hasText("Modifier le mode"))
        assertEquals("",state.activity)
        assertEquals(before,pref.all)
    }
    @Test fun boundaries(){
        user=BootikSession(role="staff")
        show()
        see(hasText("Se déconnecter"))
        rule.onNode(confirm).assertDoesNotExist()
        again(location="outside")
        rule.onNode(confirm).assertDoesNotExist()
        assertEquals(0,api.reads)
        again(sample="empty")
        see(hasText("Aucune activité autorisée sur ce site."))
        see(confirm).assertIsNotEnabled()
        again(sample="duplicate")
        see(hasText("Chargement impossible. Vérifiez les droits et la connexion."))
        rule.onNode(retail).assertDoesNotExist()
        again(sample="error")
        see(hasText("Réessayer"))
        api.mode="all"
        see(hasText("Réessayer")).performClick()
        see(retail).performClick()
        see(confirm).performClick()
        see(solo)
        assertEquals("r",state.activity)
        again(actor=BootikSession(member="other"))
        see(retail).assertIsNotSelected()
        see(confirm).assertIsNotEnabled()
        assertEquals(1,opened)
    }
}
