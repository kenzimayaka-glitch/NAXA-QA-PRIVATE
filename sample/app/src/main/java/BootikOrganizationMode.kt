package cm.naxa.bootik
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal data class BootikOrgMode(val id:String,val title:String,val description:String,val quick:List<String>)
internal object BootikOrganizationPolicy {
 private val modes=listOf(
 BootikOrgMode("solo","Je travaille seul","Pilotez directement votre activité : caisse, stock, achats et clients.",listOf("cash","stock","purchases","customers")),
 BootikOrgMode("team","Je travaille avec une équipe","Organisez les collaborateurs et leurs responsabilités sans perdre vos propres accès.",listOf("team","stock","cash","purchases")),
 BootikOrgMode("multisite","Je gère plusieurs établissements","Naviguez entre vos sites autorisés et suivez leurs opérations séparément.",listOf("stock","finance","team","purchases")))
 fun choices(role:String)=if(role=="promoteur")modes else emptyList()
 fun resolve(role:String,requested:String,allowed:List<String>):BootikOrgMode?=choices(role).firstOrNull{it.id==requested}?.let{it.copy(quick=it.quick.filter{r->r in allowed})}
 fun siteSelection(allowed:List<String>,requested:String)=requested.takeIf{it.isNotBlank()&&it in allowed}
}
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun BootikOrganizationMode(api:BootikApi,session:BootikSession,site:String,busy:Boolean,onRoute:(String)->Unit,onSite:(String)->Unit){
 if(session.role!="promoteur")return
 val english=LocalBootikEnglish.current
 val ar=LocalBootikArabic.current
 fun tr(fr:String,en:String)=if(english)en else if(!ar)fr else when(fr){
  "Comment travaillez-vous ?"->"كيف تدير نشاطك؟"
  "Modifier le mode"->"تغيير نمط العمل"
  "Choisissez votre mode de travail, sans modifier votre compte, abonnement ou droits."->"اختر نمط العمل دون تغيير الحساب أو الاشتراك أو الصلاحيات."
  "Mes établissements autorisés ("->"مواقعي المصرح بها ("
  " — Site actif"->" — الموقع الحالي"
  "Les sites supplémentaires sont ajoutés par l’administration autorisée."->"تضيف الإدارة المخولة المواقع الأخرى."
  "Préférence de présentation mémorisée sur cet appareil."->"تم حفظ تفضيل العرض على هذا الجهاز."
  else->fr
 }
 val context=androidx.compose.ui.platform.LocalContext.current
 val prefs=remember(context){context.getSharedPreferences("bootik_organization_mode",0)}
 val preferenceKey=android.net.Uri.encode(session.organization)+":"+android.net.Uri.encode(session.member)
 var selected by remember(session.organization,session.member,session.token){mutableStateOf(runCatching{prefs.getString(preferenceKey,"").orEmpty()}.getOrDefault("").takeIf{v->BootikOrganizationPolicy.choices(session.role).any{it.id==v}}.orEmpty())}
 var editing by remember(session.organization,session.member,session.token){mutableStateOf(selected.isBlank())}
 val routes=BootikWorkspacePolicy.visible(session.role,session.functionCode)
 fun modeText(mode:BootikOrgMode):Pair<String,String>{
  if(ar)return when(mode.id){
   "solo"->"أعمل بمفردي" to "أدِر الصندوق والمخزون والمشتريات والعملاء مباشرة."
   "team"->"أعمل مع فريق" to "وزّع المسؤوليات مع الاحتفاظ بصلاحياتك."
   else->"أدير عدة مواقع" to "تنقّل بين المواقع المصرح بها وتابع كل موقع على حدة."
  }
  if(!english)return mode.title to mode.description
  return when(mode.id){
   "solo"->"I work on my own" to "Manage your till, stock, purchases and customers directly."
   "team"->"I work with a team" to "Assign responsibilities while retaining your own access."
   else->"I manage multiple sites" to "Switch between authorised sites and review each one separately."
  }
 }
 AccountHeading(tr("Comment travaillez-vous ?","How do you work?"))
 val choices=BootikOrganizationPolicy.choices(session.role)
 if(!editing&&selected.isNotBlank()){
  choices.firstOrNull{it.id==selected}?.let{m->
   val (title,description)=modeText(m)
   AccountCard{
    Text(title,style=MaterialTheme.typography.titleMedium)
    Text(description)
    TextButton(enabled=!busy,onClick={editing=true}){Text(tr("Modifier le mode","Change work mode"))}
   }
  }
 }else{
  Text(tr("Choisissez votre mode de travail, sans modifier votre compte, abonnement ou droits.",
    "Choose a work mode without changing your account, plan or permissions."))
  choices.forEach{m->
   val (title,description)=modeText(m)
   AccountCard{
    AccountChoice(title,selected==m.id,!busy){
     selected=m.id
     editing=false
     runCatching{prefs.edit().putString(preferenceKey,m.id).apply()}
    }
    Text(description,style=MaterialTheme.typography.bodyMedium)
   }
  }
 }
 BootikOrganizationPolicy.resolve(session.role,selected,routes.map{it.id})?.let{m->
  val quickNames=mapOf("cash" to "Till and sales","stock" to "Stock","purchases" to "Purchases",
    "finance" to "Finance","customers" to "Customers","team" to "Team")
  FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){m.quick.forEach{id->
   val name=routes.first{it.id==id}.label
   OutlinedButton(onClick={onRoute(id)},modifier=Modifier.heightIn(min=48.dp)){
    Text(if(ar)routes.first{it.id==id}.caption(false,arabic=true) else tr(name,quickNames[id]?:name))
   }
  }}
  if(m.id=="multisite"){
   Text(tr("Mes établissements autorisés (","My sites (")+session.sites.size+")",style=MaterialTheme.typography.titleMedium)
   session.sites.forEach{s->OutlinedButton(enabled=!busy&&s.id!=site,onClick={BootikOrganizationPolicy.siteSelection(session.sites.map{it.id},s.id)?.let(onSite)}){Text(s.name+if(s.id==site)tr(" — Site actif"," · Active site") else "")}}
   Text(tr("Les sites supplémentaires sont ajoutés par l’administration autorisée.","Only an authorised administrator can add sites."))
   BootikMultisiteSummary(api,session)
  }
 }
 Text(tr("Préférence de présentation mémorisée sur cet appareil.","Your display preference is saved on this device."),style=MaterialTheme.typography.bodySmall)
}
