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
class ModalSamples {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    private val device=InstrumentationRegistry.getInstrumentation()
    private val sdk=android.os.Build.VERSION.SDK_INT

    private fun screen(content:@Composable ()->Unit){
        rule.setContent{
            androidx.compose.material3.MaterialTheme{
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)){
                    Spacer(Modifier.height(820.dp))
                    content()
                }
            }
        }
    }
    private fun locate(m:SemanticsMatcher):SemanticsNodeInteraction{
        rule.waitUntil(10000){rule.onAllNodes(m).fetchSemanticsNodes().size==1}
        return rule.onNode(m)
    }
    private fun reach(m:SemanticsMatcher)=locate(m).performScrollTo().assertIsDisplayed()
    private fun tap(s:String)=reach(hasText(s) and hasClickAction()).assertIsEnabled().performClick()
    private fun tag(s:String)=reach(hasTestTag(s)).assertIsEnabled().performClick()
    private fun modalCancel(word:String="Annuler"){
        locate(isDialog()).assertExists()
        locate(hasText(word) and hasClickAction()).assertIsDisplayed().performClick()
        rule.waitUntil(10000){rule.onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty()}
    }
    @Test fun fleet(){
        check(sdk==26)
        screen{FleetSample()}
        tag("fleet-review")
        locate(hasTestTag("fleet-confirm")).assertIsDisplayed()
        modalCancel("Corriger")
        reach(hasTestTag("fleet-review")).assertIsEnabled()
    }
    @Test fun loyalty(){
        check(sdk==26)
        screen{QrSample()}
        tap("Remplacer ce QR")
        locate(hasText("L’ancien lien ne fonctionnera plus.")).assertIsDisplayed()
        modalCancel()
        reach(hasText("Remplacer ce QR")).assertIsEnabled()
    }
    @Test fun gas(){
        screen{GasSample()}
        tag("gas-review")
        locate(hasTestTag("gas-confirm")).assertIsEnabled()
        modalCancel()
        reach(hasTestTag("gas-review")).assertIsEnabled()
    }
    @Test fun showcase(){
        screen{ShowcaseSample()}
        tag("showcase-review")
        locate(hasTestTag("showcase-confirm")).assertIsEnabled()
        locate(hasText("Vitrine A")).assertExists()
        modalCancel("Modifier")
        reach(hasTestTag("showcase-review")).assertIsEnabled()
    }
    @Test fun receipt(){
        screen{ReceiptSample()}
        tap("Associer ou comparer un PDF")
        locate(hasText("Associer cet accusé ?")).assertIsDisplayed()
        modalCancel()
        reach(hasText("Accusés associés sur cet appareil · 0"))
    }
    @Test fun discard(){
        screen{DraftSample()}
        tap("Retirer la copie locale")
        locate(hasText("Retirer la copie locale ?")).assertIsDisplayed()
        modalCancel()
        reach(hasText("Retirer la copie locale")).assertIsEnabled()
    }
    @Test fun reduced(){
        check(!android.animation.ValueAnimator.areAnimatorsEnabled())
        screen{RowSample()}
        val row=hasTestTag("catalog-line-row0")
        reach(row).assertIsNotSelected().performClick().assertIsSelected()
        reach(hasTestTag("catalog-line-row11")).assertIsNotSelected()
        reach(row).assertIsSelected()
    }
    @Test fun issue(){
        screen{PreviewSample()}
        locate(hasTestTag("bootik-logistics-unsigned")).assertExists()
        reach(hasTestTag("bootik-logistics-sign")).performClick()
        val sign=hasTestTag("bootik-logistics-sign-confirm")
        locate(sign).assertIsDisplayed()
        reach(hasTestTag("bootik-logistics-use-stamp")).assertIsOff().performClick().assertIsOn()
        locate(hasText("Annuler") and hasClickAction()).assertIsDisplayed().performClick()
        locate(hasTestTag("bootik-logistics-unsigned")).assertExists()
        rule.onNode(sign).assertDoesNotExist()
        modalCancel("Fermer")
    }
    @Test fun partner(){
        screen{PartnerSample()}
        reach(hasText("Partenaire A")).assertIsSelected()
        tap("Riz · 100 FCFA")
        tap("Stock A · 000123")
        tap("Partenaire B")
        locate(hasText("Changer de partenaire ?")).assertIsDisplayed()
        modalCancel("Garder le panier")
        reach(hasText("Partenaire A")).assertIsSelected()
        tag("example-draft")
        tap("Retirer le brouillon local")
        modalCancel("Garder le panier")
        reach(hasText("Stock A · 000123")).assertIsSelected()
    }
    @Test fun contracts(){
        screen{ContractSample()}
        tap("Choisir")
        tap("Riz · 100 FCFA / kg")
        tap("Choisir")
        tap("Stock A · 000123")
        val go=hasText("Vérifier l’autorisation") and hasClickAction()
        reach(go).assertIsNotEnabled()
        reach(hasText("Seuil (kg)") and hasSetTextAction()).performTextReplacement("1")
        reach(hasText("Stock cible (kg)") and hasSetTextAction()).performTextReplacement("5")
        reach(go).assertIsEnabled().performClick()
        locate(hasText("Autoriser le réassort ?")).assertIsDisplayed()
        modalCancel()
        reach(go).assertIsEnabled()
    }
}
