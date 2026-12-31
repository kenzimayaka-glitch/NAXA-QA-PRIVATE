package cm.naxa.bootik
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import org.json.JSONObject

@Composable internal fun AccountChoice(title:String,checked:Boolean,enabled:Boolean,choose:()->Unit){
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp)
    .selectable(checked,enabled=enabled,role=Role.RadioButton,onClick=choose)
    .padding(vertical=6.dp,horizontal=4.dp),verticalAlignment=Alignment.CenterVertically,
    horizontalArrangement=Arrangement.spacedBy(12.dp)){
  RadioButton(checked,null,enabled=enabled)
  Text(title,style=MaterialTheme.typography.bodyLarge)
 }
}
@Composable internal fun AccountCard(content:@Composable ColumnScope.()->Unit){
 Surface(Modifier.fillMaxWidth(),shape=MaterialTheme.shapes.large,
   color=MaterialTheme.colorScheme.surface,border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)){
  Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
 }
}

@Composable internal fun AccountHeading(title:String){
 Text(title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,
    color=MaterialTheme.colorScheme.primary,modifier=Modifier.semantics{heading()})
}
internal class BootikContextSelection {
 var activities by mutableStateOf<List<Pair<String,String>>>(emptyList())
 var records by mutableStateOf<List<JSONObject>>(emptyList())
 var activity by mutableStateOf("")
 var automatic by mutableStateOf(false)
}
internal val LocalSelection=staticCompositionLocalOf<BootikContextSelection?>{null}
internal fun BootikSession.navigationScope(site: String): String =
    listOf(organization, member, site, role, functionCode.orEmpty(), scopeStamp)
        .joinToString("") { "${it.length}#$it" }
internal object BootikProfilePresentation {
 private val names=mapOf("boutique" to "Boutique","superette" to "Supérette","poissonnerie" to "Poissonnerie","boulangerie" to "Boulangerie","shopping" to "Shopping","alimentation" to "Alimentation","cave" to "Cave","quincaillerie" to "Quincaillerie","parfumerie" to "Parfumerie","boucherie" to "Boucherie","ferme" to "Ferme","depot_gaz" to "Dépôt de gaz","supermarche" to "Supermarché","brocante" to "Brocante","boissons_brasseries" to "Boissons et brasseries","gaz_energie" to "Gaz et énergie","alimentaire_fmcg" to "Alimentaire FMCG","frais_surgeles" to "Frais et surgelés","hygiene_entretien" to "Hygiène et entretien","beaute_soins" to "Beauté et soins","importateur_marques" to "Importateurs","agro_intrants" to "Agro-intrants")
 private val englishProfiles=mapOf(
  "boutique" to ("Shop" to "Products, reorder levels and replenishment"),
  "superette" to ("Convenience store" to "Aisles, batches and expiry dates"),
  "poissonnerie" to ("Fish shop" to "Weight, batches and storage"),
  "boulangerie" to ("Bakery" to "Ingredients, baked goods and unsold stock"),
  "shopping" to ("Fashion and accessories" to "Variants, sizes and collections"),
  "alimentation" to ("Grocery store" to "Pack sizes, batches and dates"),
  "cave" to ("Wine and spirits" to "Bottles, crates and deposits"),
  "quincaillerie" to ("Hardware store" to "Item codes, dimensions and units"),
  "parfumerie" to ("Perfume shop" to "Ranges, sizes and batches"),
  "boucherie" to ("Butcher shop" to "Weight, cuts and storage"),
  "ferme" to ("Farm" to "Production, collection and batches"),
  "depot_gaz" to ("Gas depot" to "Brands, capacity, full and empty cylinders"),
  "supermarche" to ("Supermarket" to "Aisles, stock counts and reorder levels"),
  "brocante" to ("Second-hand goods" to "Unique items, condition and origin"),
  "boissons_brasseries" to ("Beverages and breweries" to "Crates, kegs, deposits and reservations"),
  "gaz_energie" to ("Gas and energy" to "Cylinders, depots, empties and deposits"),
  "alimentaire_fmcg" to ("Food and consumer goods" to "Pallets, cartons, batches and replenishment"),
  "frais_surgeles" to ("Fresh and frozen foods" to "Batches, temperatures and dates"),
  "hygiene_entretien" to ("Hygiene and cleaning" to "Pack sizes, pallets and batches"),
  "beaute_soins" to ("Beauty and personal care" to "Ranges, sizes and batches"),
  "importateur_marques" to ("Brand importers" to "Origin, transit, batches and landed cost"),
  "agro_intrants" to ("Agricultural inputs" to "Categories, batches and storage")
 )
 private val arabicProfiles=mapOf(
  "boutique" to ("متجر" to "المنتجات وحدود المخزون وإعادة التوريد"),
  "superette" to ("متجر صغير" to "الأقسام والدُفعات وتواريخ الصلاحية"),
  "poissonnerie" to ("متجر أسماك" to "الأوزان والدُفعات والحفظ"),
  "boulangerie" to ("مخبز" to "المكونات والمخبوزات والفائض"),
  "shopping" to ("أزياء وإكسسوارات" to "المقاسات والتشكيلات والأصناف"),
  "alimentation" to ("مواد غذائية" to "العبوات والدُفعات والتواريخ"),
  "cave" to ("متجر مشروبات" to "الزجاجات والصناديق والعبوات المرتجعة"),
  "quincaillerie" to ("متجر أدوات" to "الأصناف والأبعاد والوحدات"),
  "parfumerie" to ("عطور" to "المجموعات والأحجام والدُفعات"),
  "boucherie" to ("ملحمة" to "الأوزان والقطع والحفظ"),
  "ferme" to ("مزرعة" to "الإنتاج والجمع والدُفعات"),
  "depot_gaz" to ("مستودع غاز" to "العلامات والسعات والأسطوانات الممتلئة والفارغة"),
  "supermarche" to ("سوبرماركت" to "الأقسام والجرد وحدود إعادة الطلب"),
  "brocante" to ("مستعملات" to "القطع الفريدة والحالة والمصدر"),
  "boissons_brasseries" to ("مشروبات ومصانع مشروبات" to "الصناديق والبراميل والعبوات المرتجعة والحجوزات"),
  "gaz_energie" to ("الغاز والطاقة" to "الأسطوانات والمستودعات والعبوات المرتجعة"),
  "alimentaire_fmcg" to ("أغذية وسلع استهلاكية" to "المنصات والكراتين والدُفعات وإعادة التوريد"),
  "frais_surgeles" to ("منتجات طازجة ومجمّدة" to "الدُفعات ودرجات الحرارة والتواريخ"),
  "hygiene_entretien" to ("النظافة والعناية المنزلية" to "أحجام العبوات والمنصات والدُفعات"),
  "beaute_soins" to ("الجمال والعناية" to "المنتجات والأحجام والدُفعات"),
  "importateur_marques" to ("استيراد وتوزيع العلامات التجارية" to "المنشأ والنقل والدُفعات وتكلفة الوصول"),
  "agro_intrants" to ("مستلزمات زراعية" to "الفئات والدُفعات والتخزين")
 )
 fun label(code:String,english:Boolean=false,arabic:Boolean=false)=if(arabic)arabicProfiles[code]?.first?:"نشاط تجاري" else if(english)englishProfiles[code]?.first?:"Business" else names[code]?:"Activité commerciale"
}
@Composable private fun MasterChoice(label:String,checked:Boolean,enabled:Boolean,select:()->Unit){
 Row(Modifier.fillMaxWidth().heightIn(min=48.dp).selectable(
   selected=checked,enabled=enabled,role=Role.RadioButton,onClick=select
  ),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
  RadioButton(checked,onClick=null,enabled=enabled)
  Text(label,style=MaterialTheme.typography.bodyLarge)
 }
}

@Composable private fun MasterStatus(message:String){
 Text(message,modifier=Modifier.semantics{liveRegion=LiveRegionMode.Polite},style=MaterialTheme.typography.bodyMedium)
}
@Composable internal fun OpenBusinessAtEntry(api:BootikApi,session:BootikSession,site:String,
 selection:BootikContextSelection,enter:()->Unit,leave:()->Unit){
 val rtl=LocalBootikArabic.current
 val eng=LocalBootikEnglish.current
 if(session.role=="promoteur" && session.permits(site)){
  Text(if(rtl)"اختر نشاطك التجاري" else if(eng)"Choose your business" else "Choisissez votre activité",
   style=MaterialTheme.typography.headlineSmall,modifier=Modifier.semantics{heading()}.testTag("entry-activity"))
  Text(session.sites.first{it.id==site}.name)
  CompositionLocalProvider(LocalSelection provides selection){
   ScopedMasterPanel(api,session,site,"entry",enter)
  }
 }
 TextButton(onClick=leave){Text(if(rtl)"تسجيل الخروج" else if(eng)"Sign out" else "Se déconnecter")}
}

private fun entryHash(text:String):String = android.util.Base64.encodeToString(
 java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray()),android.util.Base64.NO_WRAP)

@Composable private fun ScopedMasterPanel(api:BootikApi,session:BootikSession,site:String,screen:String,enter:(()->Unit)?=null){
 val scope=rememberCoroutineScope()
 val english=LocalBootikEnglish.current
 val arabicUI=LocalBootikArabic.current
 fun tr(fr:String,en:String)=if(english)en else if(arabicUI)arabicIntro(fr) else fr
 val selection=LocalSelection.current?:remember{BootikContextSelection()}
 val memory=androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("bootik_entry",android.content.Context.MODE_PRIVATE)
 val namespace=remember(session,site){entryHash(session.navigationScope(site))}
 val records=selection.records
 val activity=selection.activity
 val current=records.firstOrNull{it.getString("id")==activity}
 var loading by remember{mutableStateOf(false)}
 var message by remember{mutableStateOf("")}
 var editing by remember(activity){mutableStateOf(false)}
 var expanded by remember(activity){mutableStateOf(false)}
 val locked=loading||editing
 fun choose(id:String){
  if(locked || !session.permits(site) || records.none{it.optString("id")==id})return
  if(enter==null && session.role=="promoteur")memory.edit().putString(namespace,entryHash(id+namespace)).apply()
  selection.activity=id
  expanded=false
  message=""
 }
 fun load(){
  if(locked)return
  loading=true
  message=""
  scope.launch{
   try{
    val rows=api.operation(session,site,"activities",JSONObject()).getJSONArray("activities")
    val refreshed=(0 until rows.length()).map{rows.getJSONObject(it)}
    val labels=refreshed.map{row->
     val group=when(row.optString("universe_code")){
      "retailer"->tr("Détaillants","Retailers")
      "distributor"->tr("Distributeurs","Distributors")
      else->tr("Univers non renseigné","Unspecified business type")
     }
     row.getString("id") to (row.getString("display_name")+" · "+group+" · "+
       BootikProfilePresentation.label(row.getString("profile_code"),english,arabicUI))
    }
    require(labels.all{it.first.isNotBlank()}&&labels.map{it.first}.distinct().size==labels.size)
    require(session.permits(site))
    if(enter!=null)require(refreshed.all{
     it.getString("display_name").isNotBlank() && it.getString("profile_code").isNotBlank() &&
       it.getString("universe_code") in listOf("retailer","distributor")
    })
    selection.records=refreshed
    selection.activities=labels
    if(labels.none{it.first==selection.activity})selection.activity=""
    if(enter!=null && session.role=="promoteur"){
     val saved=memory.getString(namespace,null)
     val previous=labels.firstOrNull{it.first==selection.activity}
       ?: labels.singleOrNull{entryHash(it.first+namespace)==saved}
     if(previous!=null){selection.activity=previous.first;enter()}
    }
    if(labels.isEmpty())message=tr("Aucune activité autorisée sur ce site.","No authorised businesses at this site.")
   }catch(cancel:CancellationException){throw cancel}
   catch(_:Exception){message=tr("Chargement impossible. Vérifiez les droits et la connexion.","Could not load businesses. Check permissions and connection.")}
   finally{loading=false}
  }
 }
 if(enter!=null){
  var draft by remember(namespace){mutableStateOf("")}
  LaunchedEffect(namespace){load()}
  if(loading)LinearProgressIndicator(Modifier.fillMaxWidth())
  if(message.isNotBlank())MasterStatus(message)
  if(message.isNotBlank()&&!loading){
   OutlinedButton(onClick={load()}){Text(if(arabicUI)"إعادة المحاولة" else tr("Réessayer","Try again"))}
  }
  if(!loading && message.isBlank())Column(Modifier.fillMaxWidth().selectableGroup()){
   selection.activities.forEach{(id,title)->
    MasterChoice(title,draft==id,!locked){draft=id}
   }
  }
  val selected=records.singleOrNull{it.optString("id")==draft}
  Button(enabled=!locked && message.isBlank() && selected!=null,modifier=Modifier.fillMaxWidth().testTag("entry-open"),
   onClick={if(session.permits(site)&&selected!=null){
    selection.activity=draft
    memory.edit().putString(namespace,entryHash(draft+namespace)).apply()
    enter()
   }}){
   Text(if(arabicUI)"فتح النشاط" else tr("Ouvrir cette activité","Open this business"))
  }
  TextButton(enabled=!locked,onClick={if(session.permits(site)){selection.activity="";enter()}},modifier=Modifier.testTag("entry-skip")){
   Text(if(arabicUI)"المتابعة دون اختيار" else tr("Continuer sans choisir","Continue without choosing"))
  }
  return
 }
 error("Non-entry panel unavailable in sample")
}
