package cm.naxa.bootik

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

// Draw only the change. Quantities, prices and accessibility text are never interpolated.
@Composable
internal fun tradeMotionAllowed():Boolean {
    val context=androidx.compose.ui.platform.LocalContext.current
    val reader=context.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE) as? android.view.accessibility.AccessibilityManager
    return ValueAnimator.areAnimatorsEnabled() && reader?.isTouchExplorationEnabled!=true
}

@Composable
private fun rememberTradeChange(value:Any?):Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val highlight=remember { Animatable(0f) }
    var previous by remember { mutableStateOf(value) }
    val animate=tradeMotionAllowed()
    LaunchedEffect(value,animate){
        val changed=previous!=value
        previous=value
        highlight.snapTo(if(changed && animate) 1f else 0f)
        if(changed && animate)highlight.animateTo(0f,tween(250))
    }
    return highlight
}
@Composable
internal fun Modifier.tradeSelection(change:Any?,tone:Color=MaterialTheme.colorScheme.primary):Modifier {
    val changeFactor=rememberTradeChange(change)
    return drawBehind{
        if(changeFactor.value>0f)drawRect(tone.copy(alpha=0.12f*changeFactor.value))
    }
}
