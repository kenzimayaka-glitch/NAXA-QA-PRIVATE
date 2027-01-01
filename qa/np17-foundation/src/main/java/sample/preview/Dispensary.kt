package cm.naxa.app.presentation

import androidx.compose.animation.MutableContentTransform
import androidx.compose.animation.MutableTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.navigationevent.NavigationEvent
import kotlin.math.roundToInt

/** Gesture state is read during layout, never captured at gesture start. */
internal fun returningSheet(event: () -> NavigationEvent, motion: Boolean, rtl: Boolean): MutableContentTransform {
    fun direction() = when (event().swipeEdge) {
        NavigationEvent.EDGE_RIGHT -> -1
        NavigationEvent.EDGE_LEFT -> 1
        else -> if (rtl) -1 else 1
    }
    fun fraction() = event().progress.coerceIn(0f,1f)
    return MutableContentTransform(MutableTransform(),MutableTransform()).apply {
        initialContentTransform { size ->
            val p = fraction()
            if (motion) {
                offset = IntOffset((size.width * .30f * p * direction()).roundToInt(),0)
                scale = 1f - .045f * p
                alpha = 1f - p * .32f
            }
        }
        targetContentTransform { size ->
            val rest = 1f - fraction()
            if (motion) {
                offset = IntOffset((-size.width * .065f * rest * direction()).roundToInt(),0)
                alpha = 1f - rest * .4f
            } else alpha = 0f
        }
        sharedElementProgress { if (motion) fraction() else 0f }
    }
}

internal data class Waypoint(val label: String, val glyph: ImageVector)

/** A fixed centre action and an independent location indicator. */
@Composable
internal fun StationBar(
    points: List<Waypoint>, current: Int, motion: Boolean, modifier: Modifier = Modifier, go: (Int) -> Unit
) {
    if (points.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val font = LocalDensity.current.fontScale
    val ms = if (motion) 210 else 0
    Surface(modifier.fillMaxWidth(), color=colors.surface) {
        Column {
            HorizontalDivider(color=colors.outlineVariant)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val narrow = maxWidth < 48.dp * points.size
                val cell = maxOf(48.dp, maxWidth / points.size)
                val labelStyle = MaterialTheme.typography.labelSmall.copy(
                    hyphens=androidx.compose.ui.text.style.Hyphens.Auto,
                    lineBreak=androidx.compose.ui.text.style.LineBreak.Paragraph)
                val layout=androidx.compose.ui.text.rememberTextMeasurer()
                val textRoom=with(LocalDensity.current) { (cell-3.dp).roundToPx() }
                val canLabel = font <= 1.45f && cell >= 56.dp && points.all {
                    !layout.measure(it.label,style=labelStyle,maxLines=3,
                        constraints=Constraints(maxWidth=textRoom)).hasVisualOverflow
                }
                val x by animateDpAsState(cell * current.coerceIn(points.indices), tween(ms),label="Location")
                val horizontal = rememberScrollState()
                LaunchedEffect(cell,current,narrow) {
                    if (narrow && current in points.indices) horizontal.scrollTo((horizontal.maxValue * current.toFloat() / (points.size-1).coerceAtLeast(1)).roundToInt())
                }
                Column {
                if(!canLabel && current in points.indices) {
                    Text(points[current].label,Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=3.dp)
                        .testTag("selected_waypoint").clearAndSetSemantics {},
                        textAlign=TextAlign.Center,color=colors.onSurface,style=labelStyle)
                }
                Box(if (narrow) Modifier.horizontalScroll(horizontal) else Modifier.fillMaxWidth()) {
                    if (current in points.indices) Spacer(Modifier.offset(x + (cell - 28.dp) / 2)
                        .width(28.dp).height(4.dp).background(colors.primary,CircleShape))
                    Row(Modifier.selectableGroup(),verticalAlignment=Alignment.Top) {
                        points.forEachIndexed { i, item ->
                            val active = current == i
                            val centre = points.size == 5 && i == 2
                            val touch=remember { MutableInteractionSource() }
                            val down by touch.collectIsPressedAsState()
                            val zoom by animateFloatAsState(if (motion && down) .92f else 1f,
                                tween(if(motion)110 else 0),label="Press")
                            Column(Modifier.width(cell).heightIn(min=56.dp).testTag("workspace_tab_"+i)
                                .selectable(active,interactionSource=touch,indication=ripple(),role=Role.Tab) { go(i) }
                                .semantics(mergeDescendants=true) { text=androidx.compose.ui.text.AnnotatedString(item.label) }
                                .padding(top=7.dp,bottom=6.dp),
                                horizontalAlignment=Alignment.CenterHorizontally) {
                                Box(Modifier.size(42.dp,36.dp).graphicsLayer { scaleX=zoom; scaleY=zoom }
                                    .background(if(centre)colors.primary else Color.Transparent,
                                        RoundedCornerShape(13.dp)), contentAlignment=Alignment.Center) {
                                    Icon(item.glyph,null,Modifier.size(if(centre)25.dp else 22.dp),
                                        tint=if(centre) colors.onPrimary else if(active) colors.primary else colors.onSurface)
                                }
                                if(canLabel) Text(item.label,Modifier.clearAndSetSemantics{}.padding(horizontal=1.dp),
                                    textAlign=TextAlign.Center,color=colors.onSurface,style=labelStyle)
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

/** Keep the selected option fully visible, including the added check mark.
 * Screen readers receive the translated name directly on the actionable radio node. */
@Composable
internal fun ChoiceTrack(labels: List<String>, index: Int, enabled: Boolean, motion: Boolean, change: (Int)->Unit) {
    if (labels.isEmpty()) return
    val scroll = rememberScrollState()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptic = LocalHapticFeedback.current
    val colors=MaterialTheme.colorScheme
    var span by remember(rtl,index,labels) { mutableStateOf<IntRange?>(null) }
    LaunchedEffect(span,scroll.viewportSize) {
        val bounds=span ?: return@LaunchedEffect
        val width=scroll.viewportSize
        if (width==0) return@LaunchedEffect
        val destination=when {
            bounds.first < scroll.value -> bounds.first
            bounds.last > scroll.value+width -> bounds.last-width
            else -> return@LaunchedEffect
        }.coerceIn(0,scroll.maxValue)
        if (motion) scroll.animateScrollTo(destination, tween(200)) else scroll.scrollTo(destination)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cap=maxWidth.coerceIn(48.dp,300.dp)
        Row(Modifier.fillMaxWidth().horizontalScroll(scroll).selectableGroup(),
            horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            labels.forEachIndexed { i,name ->
                val active = index==i
                val fill by animateColorAsState(if(active) colors.primaryContainer else colors.surfaceContainerLow,
                    tween(if(motion)160 else 0),label="Choice")
                // Child coordinates belong to the content row, independent of the viewport offset.
                Row(Modifier.widthIn(min=48.dp,max=cap).onGloballyPositioned { node ->
                    if(active && node.isAttached) {
                        val left=node.positionInParent().x.roundToInt()
                        val start=if(rtl) (node.parentLayoutCoordinates?.size?.width ?: node.size.width)-left-node.size.width else left
                        span=start..(start+node.size.width)
                    }
                }.clip(RoundedCornerShape(16.dp))
                    .selectable(active,enabled=enabled,role=Role.RadioButton) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        change(i)
                    }.semantics(mergeDescendants=true) { text=androidx.compose.ui.text.AnnotatedString(name) }
                    .heightIn(min=48.dp).background(fill).padding(horizontal=10.dp,vertical=9.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                    if(active && cap>=88.dp) Icon(Icons.Rounded.Check,null,Modifier.size(18.dp),tint=colors.primary)
                    Text(name,Modifier.clearAndSetSemantics{},style=MaterialTheme.typography.labelLarge,
                        color=if (enabled) colors.onSurface else colors.onSurfaceVariant)
                }
            }
        }
    }
}

/** The caption grows with font size. The fade behind it is tied to its own measured height. */
@Composable
internal fun PhotoLead(painter: Painter, height: Dp, motion: Boolean, offset: () -> Int,
                       readyTag: String?, modifier: Modifier=Modifier, caption: @Composable ColumnScope.()->Unit) {
    val bg=MaterialTheme.colorScheme.surface
    Box(modifier.fillMaxWidth().heightIn(min=height).clipToBounds().background(bg),contentAlignment=Alignment.BottomStart) {
        Image(painter,null,Modifier.matchParentSize()
            .then(if(readyTag==null)Modifier else Modifier.testTag(readyTag))
            .graphicsLayer {
                if(motion) {
                    val p=(offset()/size.height.coerceAtLeast(1f)).coerceIn(0f,1f)
                    scaleX=1f+p*.15f
                    scaleY=scaleX
                    translationY=p*size.height*.065f
                }
            },contentScale=ContentScale.Crop)
        Column(Modifier.fillMaxWidth().padding(top=64.dp)) {
            Spacer(Modifier.fillMaxWidth().height(45.dp).background(Brush.verticalGradient(
                listOf(bg.copy(alpha=0f),bg.copy(alpha=.91f)))))
            Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(bg.copy(alpha=.91f),bg)))
                .padding(horizontal=18.dp,vertical=8.dp),verticalArrangement=Arrangement.spacedBy(5.dp),content=caption)
        }
    }
}
