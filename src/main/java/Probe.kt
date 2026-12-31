package qa.synthetic.services.visual
import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*

class Harness: androidx.activity.ComponentActivity()

internal fun commercialPhotoPaths(activity:String?,login:Boolean=false):List<String> = when {
    login -> listOf("media/office.jpg","media/workspace.jpg","media/printing.jpg","media/teamwork.jpg")
    activity=="impression" -> listOf("media/printing.jpg","media/stationery.jpg")
    activity=="menuiserie" -> listOf("media/wood-stock.jpg","media/furniture.jpg")
    activity=="domicile" -> listOf("media/painting.jpg","media/teamwork.jpg")
    activity=="pressing" -> listOf("media/pressing.webp","media/office.jpg","media/workspace.jpg")
    activity=="coiffure" -> listOf("media/coiffure.webp","media/office.jpg","media/workspace.jpg")
    activity=="couture" -> listOf("media/couture.webp","media/office.jpg","media/workspace.jpg")
    activity=="beaute" -> listOf("media/beaute.webp","media/office.jpg","media/workspace.jpg")
    activity=="parfumerie" -> listOf("media/parfumerie.webp","media/office.jpg","media/workspace.jpg")
    activity=="reparation" -> listOf("media/reparation.webp","media/office.jpg","media/workspace.jpg")
    activity=="garage" -> listOf("media/garage.webp","media/office.jpg","media/workspace.jpg")
    activity=="nettoyage" -> listOf("media/nettoyage.webp","media/office.jpg","media/workspace.jpg")
    activity=="photo_evenementiel" -> listOf("media/photo_evenementiel.webp","media/office.jpg","media/workspace.jpg")
    else -> listOf("media/office.jpg","media/workspace.jpg")
}

@Composable
internal fun BusinessPhotoBackdrop(activity:String?=null,login:Boolean=false,modifier:Modifier=Modifier) {
    val context=LocalContext.current
    val paths=remember(activity,login){commercialPhotoPaths(activity,login)}
    val photo by key(paths, context) {
        produceState<androidx.compose.ui.graphics.ImageBitmap?>(null) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                paths.firstNotNullOfOrNull { path ->
                    runCatching { context.assets.open(path).use { BitmapFactory.decodeStream(it) } }.getOrNull()?.asImageBitmap()
                }
            }
        }
    }
    Box(modifier.background(Color(0xFF221E1E)).testTag("business-photo-backdrop")) {
        photo?.let { Image(it,contentDescription=null,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop) }
        Box(Modifier.fillMaxSize().background(if (login) Color(0x18000000) else Color(0x50000000)))
    }
}

private class WorkspaceHeaderReveal : NestedScrollConnection {
    var offsetPx by mutableFloatStateOf(0f)
        private set
    private var heightPx = 0f

    fun setHeight(height: Float) {
        heightPx = height
        if (offsetPx > heightPx) offsetPx = heightPx
    }

    private fun shift(deltaY: Float): Offset {
        val previous = offsetPx
        val next = (previous - deltaY).coerceIn(0f, heightPx)
        if (next != previous) offsetPx = next
        return Offset(0f, previous - next)
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
        if (available.y < 0f) shift(available.y) else Offset.Zero

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (available.y > 0f) shift(available.y) else Offset.Zero
}

// Disposable UI harness. No customer, account, backend, credentials or access policies.
private enum class AppRoute { AGENDA }
@Composable private fun NaxaServicesWordmark() { Text("NAXA Services", color=Color.White) }
private fun tabTitle(d:AppRoute,en:Boolean,ar:Boolean,ff:Boolean)=if(ar)"المواعيد" else if(en)"Schedule" else "Agenda"
@Composable fun Viewport(activityProfile:String,locale:String,onTap:()->Unit) {
    val headerReveal = remember { WorkspaceHeaderReveal() }
    val dashboardList = rememberLazyListState()
    val dashboardContext=LocalContext.current
    val destination=AppRoute.AGENDA
    val siteId=0
    val siteIds=setOf(0)
    val appointmentsToday:Int?=2
    val onNavigate:(AppRoute)->Unit={onTap()}
    val motionAllowed=android.animation.ValueAnimator.areAnimatorsEnabled() &&
        dashboardContext.getSystemService(android.view.accessibility.AccessibilityManager::class.java)?.isTouchExplorationEnabled != true &&
        androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.3f
    LazyColumn(Modifier.fillMaxSize().nestedScroll(headerReveal).testTag("list"),state=dashboardList) {
        item { Spacer(Modifier.height(54.dp).onSizeChanged { headerReveal.setHeight(it.height.toFloat()) }) }
        item {
            Box(Modifier.testTag("home-task").fillMaxWidth().heightIn(min=158.dp).clip(MaterialTheme.shapes.large).clickable { onNavigate(destination) }) {
                BusinessPhotoBackdrop(activity=activityProfile,modifier=Modifier.matchParentSize().graphicsLayer {
                    // Nested scroll consumes the header before advancing the list.
                    val offset=if(motionAllowed) headerReveal.offsetPx +
                        (if(dashboardList.firstVisibleItemIndex==1) dashboardList.firstVisibleItemScrollOffset else 0)
                        else 0f
                    scaleX=1.08f; scaleY=1.08f; translationY=(offset*.12f).coerceAtMost(size.height*.035f)
                })
                Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .drawWithCache {
                        // Keep the old fade for the four existing profiles. On the nine
                        // light covers, reach the minimum scrim before the first title.
                        val shade = if (commercialPhotoPaths(activityProfile).first().endsWith(".webp")) {
                            val stop = (18.dp.toPx() / size.height.coerceAtLeast(1f)).coerceAtMost(.99f)
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                0f to Color.Transparent, stop to Color(0x5A000000), 1f to Color(0xDF000000)
                            )
                        } else androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, Color(0xDF000000)))
                        onDrawBehind { drawRect(brush = shade) }
                    }
                    .padding(start=18.dp,top=12.dp,bottom=18.dp,end=18.dp)) {
                    Box(Modifier.background(Color(0xCC0E1116), MaterialTheme.shapes.small).padding(horizontal=8.dp)) {
                        NaxaServicesWordmark()
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(tabTitle(destination,locale=="en",locale=="ar",locale=="ff-CM"),color=Color.White,
                        style=MaterialTheme.typography.headlineMedium)
                    if (destination == AppRoute.AGENDA && siteId in siteIds && appointmentsToday != null) {
                        Text((if(locale=="ar") "مواعيد اليوم" else if(locale=="en") "Appointments today" else if(locale=="ff-CM") "Tummbere hannde" else "Rendez-vous du jour")+" · "+appointmentsToday,
                            color=Color.White,style=MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(1100.dp)) }
    }
}
fun interruptedScroll() {
    val h = WorkspaceHeaderReveal()
    h.setHeight(80f)
    val source=NestedScrollSource.Drag
    check(h.onPreScroll(Offset(0f,-35f),source).y == -35f)
    check(h.onPostScroll(Offset.Zero,Offset(0f,11f),source).y == 11f)
    check(h.offsetPx==24f)
    check(h.onPreScroll(Offset(0f,-150f),source).y == -56f)
    h.setHeight(60f)
    check(h.offsetPx==60f)
    check(h.onPostScroll(Offset.Zero,Offset(0f,110f),source).y == 60f && h.offsetPx==0f)
}
