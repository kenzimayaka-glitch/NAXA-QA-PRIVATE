package qa.choices

import android.animation.ValueAnimator
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Composable
internal fun WorkChoices(labels:List<String>,selected:Int,enabled:Boolean=true,select:(Int)->Unit) {
    if(labels.isEmpty()) return
    val haptic=LocalHapticFeedback.current
    val motion=naxaMotionEnabled()
    val state=rememberScrollState()
    val rtl=LocalLayoutDirection.current==LayoutDirection.Rtl
    var bounds by remember(selected,rtl) { mutableStateOf<Pair<Int,Int>?>(null) }
    LaunchedEffect(bounds,state.viewportSize) {
        val (start,end)=bounds ?: return@LaunchedEffect
        if(state.viewportSize==0) return@LaunchedEffect
        val offset=when {
            start<state.value -> start
            end>state.value+state.viewportSize -> end-state.viewportSize
            else -> return@LaunchedEffect
        }
        if(motion) state.animateScrollTo(offset) else state.scrollTo(offset)
    }
    // Use one bounded strip. All choices remain discoverable by switch access.
    Row(Modifier.fillMaxWidth().horizontalScroll(state).selectableGroup(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { index, label ->
            val active=selected==index
            val draw by androidx.compose.animation.core.animateFloatAsState(if(active) 1f else 0f,
                tween(if(motion) NaxaMotion.feedback else 0),label="Choix")
            val fill=androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.surfaceContainer,
                MaterialTheme.colorScheme.primaryContainer,draw)
            Row(Modifier.widthIn(min=48.dp,max=260.dp).onPlaced { coordinates ->
                if (active) {
                    val left=coordinates.positionInParent().x.toInt()
                    val width=coordinates.size.width
                    val start=if(rtl) (coordinates.parentLayoutCoordinates?.size?.width ?: width)-left-width else left
                    bounds=start to start+width
                }
            }.clip(MaterialTheme.shapes.medium)
                .selectable(active, enabled=enabled,role=Role.RadioButton) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    select(index)
                }.heightIn(min=48.dp).background(fill).padding(horizontal=14.dp,vertical=8.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                if(active) Icon(Icons.Rounded.Check,null,Modifier.size(17.dp),tint=NaxaGreen)
                Text(workText(label),style=MaterialTheme.typography.labelLarge,color=if(enabled) NaxaInk else NaxaMuted)
            }
        }
    }
}

internal object NaxaMotion {
    const val press = 120
    const val feedback = 190
    const val step = 260
    const val screen = 350
    const val hero = 450
}

internal val LocalNaxaMotion = staticCompositionLocalOf { ValueAnimator.areAnimatorsEnabled() }

@Composable
internal fun naxaMotionEnabled() = LocalNaxaMotion.current

internal val NaxaGreen @Composable get() = MaterialTheme.colorScheme.primary
internal val NaxaInk @Composable get() = MaterialTheme.colorScheme.onSurface
internal val NaxaMuted @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

internal val LocalWorkspaceEnglish = compositionLocalOf { false }
internal fun workspaceLabel(label: String, english: Boolean): String =
    if (english) englishLabels[label] ?: workLabels[label] ?: officeEnglish[label] ?: storeText(label,"en") else label
private val englishLabels = mapOf(
    "Rapports" to "Reports", "Rapports et sécurité" to "Reports and security",
)
@Composable
internal fun workText(label: String): String = when (StoreLocale.current) {
    "ar" -> storeText(label, "ar")
    "en" -> workspaceLabel(label, true)
    else -> workspaceLabel(label, LocalWorkspaceEnglish.current)
}
private val workLabels = mapOf(
    "Actif" to "Active", "Refusé" to "Declined", "Refusée" to "Declined", "Annulée" to "Cancelled",
    "Sur cette page" to "On this page", "Sans état" to "No status", "Toutes" to "All", "Tous" to "All",
)

internal val StoreLocale = compositionLocalOf { "fr" }
internal fun storeText(fr:String, code:String):String = when(code) {
    "en" -> translations[fr]?.first ?: backupTranslations[fr]?.first ?: additionalOfficeLabels[fr]?.first ?: officeEnglish[fr] ?: fr
    "ar" -> translations[fr]?.second ?: backupTranslations[fr]?.second ?: additionalOfficeLabels[fr]?.second ?: officeArabic[fr] ?: fr
    else -> fr
}
private val translations = mapOf(
    "Accepté" to ("Accepted" to "مقبول"),
    "Refusé" to ("Declined" to "مرفوض"),
    "Tous" to ("All" to "الكل"),
)

internal val officeEnglish=mapOf(
    "Refusé" to "Declined",
)
internal val additionalOfficeLabels = mapOf(
    "Transmis" to ("Sent" to "تم الإرسال"),
)
internal val officeArabic = mapOf(
    "Tout" to "الكل",
)

internal val backupTranslations = mapOf(
    "Chaque jour" to ("Every day" to "كل يوم"),
)

