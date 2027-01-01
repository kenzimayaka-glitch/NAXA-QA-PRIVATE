package cm.naxa.app.presentation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Only recorded days are interactive. A gap never creates a record.
 * The calendar has a fixed number of weeks, even for widely spaced dates. */
@Composable
internal fun ReadingCalendar(
    days: List<Pair<LocalDate,Long?>>, selected: Int, locale: Locale, motion: Boolean,
    describe: (LocalDate,Long?) -> String, choose: (Int)->Unit
) {
    val date=days.getOrNull(selected)?.first ?: return
    val month=YearMonth.from(date)
    val start=month.atDay(1)
    val pad=start.dayOfWeek.value-1
    val slots=remember(days,month) { days.indices.filter { YearMonth.from(days[it].first)==month }
        .associateBy { days[it].first.dayOfMonth + pad - 1 } }
    val peak=remember(days) { (days.mapNotNull { it.second }.maxOrNull() ?: 0L).coerceAtLeast(1L) }
    val palette=MaterialTheme.colorScheme
    val surface=MaterialTheme.shapes.small
    val density=LocalDensity.current.fontScale
    Text(remember(month,locale) { start.format(DateTimeFormatter.ofPattern("LLLL yyyy",locale)) },
        Modifier.semantics { heading() },style=MaterialTheme.typography.titleMedium,color=palette.onSurface)
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val safeCell=maxOf(48.dp,34.dp*density)
        val width=maxOf(maxWidth,safeCell*7)
        val scroll=rememberScrollState()
        val dayColumn=(date.dayOfMonth-1+pad)%7
        LaunchedEffect(dayColumn,scroll.viewportSize,scroll.maxValue) {
            if(scroll.viewportSize>0 && scroll.maxValue in 1 until Int.MAX_VALUE) {
                val step=(scroll.viewportSize+scroll.maxValue)/7f
                val left=step*dayColumn
                if(left<scroll.value || left+step>scroll.value+scroll.viewportSize) {
                    val target=((dayColumn+.5f)*step-scroll.viewportSize*.5f).toInt().coerceIn(0,scroll.maxValue)
                    if(motion) scroll.animateScrollTo(target,tween(190)) else scroll.scrollTo(target)
                }
            }
        }
        Column(Modifier.horizontalScroll(scroll).width(width)) {
            Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
                repeat(7) { col ->
                    Text(java.time.DayOfWeek.of(col+1).getDisplayName(java.time.format.TextStyle.SHORT, locale),
                        Modifier.weight(1f),color=palette.onSurfaceVariant,style=MaterialTheme.typography.labelSmall,
                        textAlign=androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
            repeat(6) { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    repeat(7) { col ->
                        val slot=row*7+col
                        val day=slot-pad+1
                        val i=slots[slot]
                        val frame=Modifier.weight(1f).heightIn(min=48.dp).fillMaxHeight()
                        when {
                            day !in 1..month.lengthOfMonth() -> Spacer(frame)
                            i==null -> Box(frame,contentAlignment=Alignment.Center) {
                                Text("—",Modifier.clearAndSetSemantics {},color=palette.onSurfaceVariant)
                            }
                            else -> key(days[i].first) {
                                val (stamp,n)=days[i]
                                val chosen=i==selected
                                val label=describe(stamp,n)
                                val portion by animateFloatAsState(
                                    if(n==null)0f else (n.toDouble()/peak).coerceIn(0.0,1.0).toFloat(),
                                    tween(if(motion) 280 else 0),label="Day")
                                Box(frame.clip(surface).selectable(chosen,role=Role.RadioButton) { choose(i) }
                                    .semantics { contentDescription=label }
                                    .padding(2.dp).border(if(chosen)2.dp else 1.dp,
                                        if(chosen) palette.primary else palette.outlineVariant,surface)
                                    .padding(4.dp),contentAlignment=Alignment.Center) {
                                    Column(Modifier.clearAndSetSemantics {},horizontalAlignment=Alignment.CenterHorizontally) {
                                        Text(day.toString(),style=MaterialTheme.typography.labelLarge,color=palette.onSurface)
                                        when(n) {
                                            null -> Text("?",color=palette.onSurface)
                                            0L -> Text("0",color=palette.onSurface)
                                            else -> Spacer(Modifier.fillMaxWidth().height(7.dp).graphicsLayer {
                                                scaleX=portion
                                            }.background(palette.primary,surface))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
