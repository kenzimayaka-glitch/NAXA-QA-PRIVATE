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
import android.graphics.Bitmap
import androidx.compose.foundation.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.graphics.asImageBitmap
import org.json.JSONArray

// All dependencies below are inert UI inputs. Any attempted business command fails the test.
private fun tr(fr:String,en:String,ar:String)=fr
private fun t(fr:String,en:String,ar:String)=fr
private const val busy=false
private fun mutation():Unit=error("Unexpected mutation")
private val LocalBootikArabic=compositionLocalOf{false}
class MainActivity:androidx.activity.ComponentActivity()
@Composable internal fun FleetSample(){
 var confirm by remember{mutableStateOf<String?>(null)}
 var summary by remember{mutableStateOf("")}
 val ref="Test 26"; val cmd="fixture"; val valid=true; val review=listOf("Dépôt A")
 fun load(s:String)=mutation()
  Button(onClick={summary=(review+ref).joinToString("\n");confirm=cmd},enabled=valid,
   modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("fleet-review")){Text(tr("Vérifier","Review","تحقق"))}
 confirm?.let{cmd->
  AlertDialog(onDismissRequest={confirm=null},title={Text(tr("Confirmer les données","Confirm details","تأكيد البيانات"))},text={Text(summary)},
   confirmButton={TextButton(onClick={confirm=null;load(cmd)},modifier=Modifier.testTag("fleet-confirm")){Text(tr("Enregistrer","Save","حفظ"))}},
   dismissButton={TextButton(onClick={confirm=null}){Text(tr("Corriger","Edit","تصحيح"))}})
 }
}
@Composable internal fun GasSample(){
 var confirm by remember{mutableStateOf(false)}
 val action="Test";val payload="fixture";val ready=true
 val summary=listOf("Dépôt","Bouteille exemple")
 fun label(s:String)="Bouteille exemple"
 fun send(message:String)=mutation()
   Button({confirm=true},Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("gas-review"),enabled=ready){
    Text(tr("Vérifier","Review","تحقق"))
   }
   if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text(label(action))},
    text={LazyColumn(Modifier.heightIn(max=320.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){items(summary){Text(it)}}},
    confirmButton={Button({confirm=false;send(payload)},Modifier.heightIn(min=48.dp).testTag("gas-confirm"),enabled=ready){Text(tr("Confirmer","Confirm","تأكيد"))}},
    dismissButton={TextButton({confirm=false},Modifier.heightIn(min=48.dp)){Text(tr("Annuler","Cancel","إلغاء"))}})
}
internal data class ShowcaseEntry(val id: String, val name: String, val unit: String,
    val price: String = "", val stock: Boolean = false, val photo: Bitmap? = null) {
    fun valid() = id.isNotBlank() && price.matches(Regex("[1-9][0-9]{0,9}"))
}
private fun validShowcase(title: String, entries: List<ShowcaseEntry>) =
    title.trim().length in 1..42 && title.none { it.isISOControl() } && entries.size in 1..10 &&
        entries.all { it.valid() } && entries.distinctBy { it.id }.size == entries.size &&
        entries.count { it.photo != null } <= 3

private class ShowcaseIssue(val title:String,val items:List<ShowcaseEntry>)
@Composable internal fun ShowcaseSample(){
 var review by remember{mutableStateOf(false)}
 val canEdit=true; val title="Vitrine A"
 val selected=listOf(ShowcaseEntry("1","Riz","kg","100"))
 val links=emptyList<String>()
 fun publish(x:ShowcaseIssue)=mutation()
    Button(enabled = canEdit && validShowcase(title, selected) && links.size < 10, onClick = { review = true },
        modifier = Modifier.fillMaxWidth().testTag("showcase-review")) {
        Text(tr("Vérifier avant publication", "Review before publishing","التحقق قبل النشر"))
    }
    if (review) AlertDialog(onDismissRequest = { review = false }, title = { Text(title.trim()) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Toute personne disposant du lien pourra ouvrir le PDF pendant 7 jours. Révoquer le lien n’efface pas les copies reçues.",
                "Anyone with the link can open the PDF for 7 days. Revoking the link does not erase downloaded copies.","سيتمكن أي شخص لديه الرابط من فتح ملف PDF لمدة 7 أيام. لا يؤدي إلغاء الرابط إلى حذف النسخ المستلمة."))
            selected.forEach { entry ->
                Text(entry.name + " · " + entry.price + " FCFA / " + entry.unit)
                if (entry.stock) Text(tr("Disponibilité indicative", "Indicative availability","التوافر التقريبي"))
                entry.photo?.let { Image(it.asImageBitmap(), entry.name, Modifier.size(48.dp)) }
            }
        }
    }, confirmButton = {
        TextButton(enabled = canEdit, modifier = Modifier.testTag("showcase-confirm"), onClick = {
            review = false
            publish(ShowcaseIssue(title.trim(), selected))
        }) { Text(tr("Créer le lien", "Create link","إنشاء الرابط")) }
    }, dismissButton = {
        TextButton(onClick = { review = false }) { Text(tr("Modifier", "Edit","تعديل")) }
    })
}
@Composable internal fun QrSample(){
 var decision by remember{mutableStateOf<Pair<String,()->Unit>?>(null)}
 fun run(name:String)=mutation()
        @Composable fun action(label:String,ok:Boolean=true,click:()->Unit){
            OutlinedButton(enabled=ok&&!busy,onClick=click,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(label)}
        }
                                action(t("Remplacer ce QR","Replace QR","استبدال هذا الرمز")){decision=t("L’ancien lien ne fonctionnera plus.","The old link will stop working.","لن يعمل الرابط القديم بعد ذلك.") to {run("rotate-join")}}
        decision?.let{d->AlertDialog(onDismissRequest={decision=null},title={Text(t("Confirmer","Confirm","تأكيد"))},text={Text(d.first)},
            dismissButton={TextButton(onClick={decision=null}){Text(t("Annuler","Cancel","إلغاء"))}},
            confirmButton={Button(onClick={decision=null;d.second()}){Text(t("Confirmer","Confirm","تأكيد"))}})}
}
@Composable private fun TradeChoice(label:String,selected:Boolean,enabled:Boolean,onSelect:()->Unit) {
 val colors=MaterialTheme.colorScheme
 Row(
  Modifier.fillMaxWidth().heightIn(min=48.dp)
   .background(if(selected)colors.primaryContainer else colors.surface,MaterialTheme.shapes.small)
   .selectable(selected=selected,enabled=enabled,role=Role.RadioButton,onClick=onSelect)
   .padding(horizontal=10.dp,vertical=8.dp),
  verticalAlignment=Alignment.CenterVertically,
  horizontalArrangement=Arrangement.spacedBy(12.dp)
 ) {
  RadioButton(selected=selected,onClick=null,enabled=enabled)
  Text(label,Modifier.weight(1f),color=if(selected)colors.onPrimaryContainer else colors.onSurface)
 }
}

private fun product()=JSONObject().put("display_name","Riz").put("price_fcfa","100").put("id","p").put("base_unit_code","kg")
private fun stock()=JSONObject().put("display_name","Stock A").put("barcode","000123").put("balance_id","s")
@Composable internal fun PartnerSample(){
 var discard by remember{mutableStateOf(false)}
 var changePartner by remember{mutableStateOf<String?>(null)}
 var attempted by remember{mutableStateOf(false)}
 var offer by remember{mutableStateOf("")}
 var balance by remember{mutableStateOf("")}
 var quantity by remember{mutableStateOf("")}
 var price by remember{mutableStateOf("")}
 val local=false
 val links=listOf("A","B").map{JSONObject().put("id",it).put("partner_name","Partenaire "+it)}
 val link="A"
 val published=listOf(product())
 val matching=listOf(stock())
 val cart=listOf("sample")
 fun selectPartner(id:String)=mutation()
 fun edit(id:String,x:List<String>)=mutation()
    Column(Modifier.selectableGroup()){
     links.forEach{x->
      val id=x.getString("id")
      TradeChoice(x.getString("partner_name"),link==id,!busy&&!attempted){
       if(link!=id&&cart.isNotEmpty())changePartner=id else selectPartner(id)
      }
     }
    }
     Column(Modifier.selectableGroup()){
      published.forEach{x->
       val id=x.getString("id")
       TradeChoice(x.getString("display_name")+" · "+x.getString("price_fcfa")+" FCFA",offer==id,!busy){
        if(offer!=id){offer=id;balance="";quantity=""}
       }
      }
     }
 if(offer.isNotEmpty()){
     Column(Modifier.selectableGroup()){
      matching.forEach{x->
       val id=x.getString("balance_id")
       TradeChoice(x.getString("display_name")+" · "+x.getString("barcode"),balance==id,!busy){
        if(balance!=id){balance=id;price=""}
       }
      }
     }
 }
 if(balance.isNotEmpty())Button({attempted=true},Modifier.testTag("example-draft")){Text("Exemple local")}
      if(attempted)TextButton(enabled=!busy&&!local,onClick={discard=true}){
       Text(tr("Retirer le brouillon local","Remove local draft","إزالة المسودة المحلية"))
      }
 if(discard)AlertDialog(onDismissRequest={discard=false},
  title={Text(tr("Retirer le brouillon local ?","Remove local draft?","إزالة المسودة المحلية؟"))},
  text={Text(tr("Vérifiez d’abord vos commandes. Cette action n’annule aucune commande transmise.",
   "Check your orders first. This does not cancel a submitted order.","راجع طلباتك أولًا. لن يؤدي ذلك إلى إلغاء طلب سبق إرساله."))},
  confirmButton={TextButton(onClick={discard=false;edit(link,emptyList())}){Text(tr("Retirer","Remove","إزالة"))}},
  dismissButton={TextButton(onClick={discard=false}){Text(tr("Garder le panier","Keep basket","الاحتفاظ بالسلة"))}})
 changePartner?.let{next->
  AlertDialog(onDismissRequest={changePartner=null},
   title={Text(tr("Changer de partenaire ?","Switch partner?","تغيير الشريك؟"))},
   text={Text(tr("Le panier actuel sera vidé.","Your current basket will be cleared.","سيُفرَّغ محتوى السلة الحالية."))},
   confirmButton={TextButton(onClick={selectPartner(next);changePartner=null}){Text(tr("Changer de partenaire","Switch partner","تغيير الشريك"))}},
   dismissButton={TextButton(onClick={changePartner=null}){Text(tr("Garder le panier","Keep basket","الاحتفاظ بالسلة"))}})
 }
}
private enum class DsfAction { RECEIPT }
private class DemoRecord(val template:String="normal",val year:Int=2026)
@Composable internal fun ReceiptSample(){
 val receipts=JSONArray()
 val active=true
 val record=DemoRecord()
 var pdf by remember{mutableStateOf<String?>(null)}
 fun pick(action:DsfAction){pdf="sample"}
 fun linkPdf()=mutation()
 fun closePdf(){pdf=null}
    Text(t("Accusés associés sur cet appareil · ", "Linked receipts on this device · ","إيصالات مرتبطة على هذا الجهاز · ") + receipts.length())
    OutlinedButton(enabled = active, onClick = { pick(DsfAction.RECEIPT) }) {
        Text(t("Associer ou comparer un PDF", "Link or compare a PDF","ربط ملف PDF أو مقارنته"))
    }
    pdf?.let { hash ->
        AlertDialog(onDismissRequest = { closePdf() },
            title = { Text(t("Associer cet accusé ?", "Link this receipt?","ربط هذا الإيصال؟")) },
            text = { Text(record.template.uppercase() + " · " + record.year + "\n" +
                t("Confirmez que cet accusé correspond au classeur relu. Seule l’empreinte du PDF sera enregistrée. L’authenticité reste à vérifier.",
                    "Confirm this receipt is for the reviewed workbook. Only the PDF fingerprint is stored. Its authenticity still needs verification.","تأكد من أن الإيصال يخص المصنف الذي راجعته. ستُحفظ بصمة ملف PDF فقط. يجب التحقق من صحته.")) },
            confirmButton = { TextButton(onClick = { linkPdf() }) { Text(t("Associer", "Link","ربط")) } },
            dismissButton = { TextButton(onClick = { closePdf() }) { Text(t("Annuler", "Cancel","إلغاء")) } })
    }
}
@Composable internal fun PreviewSample(){
 var preview by remember{mutableStateOf<String?>("Bon A")}
 var signatureConfirmation by remember{mutableStateOf(false)}
 var useStamp by remember{mutableStateOf(false)}
 val signable=true
 fun refreshSignature(action:String,stamp:Boolean)=mutation()
 fun export(doc:String)=mutation()
 fun outputDocument()="example"
 preview?.let{title->
  if(signatureConfirmation)AlertDialog(
   onDismissRequest={if(!busy)signatureConfirmation=false},
   title={Text(tr("Signer ce bon dans BOOTIK","Sign this document in BOOTIK","توقيع هذا السند في BOOTIK"),modifier=Modifier.semantics{heading()})},
   text={
    Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
     Text(tr("Votre compte et la date seront enregistrés sur ce bon. Cette action ne déclenche aucun paiement.","Your account and the date will be recorded. This action does not make a payment.","سيُسجّل حسابك والتاريخ على السند. هذا الإجراء لا ينفّذ أي دفع."))
     Row(Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("bootik-logistics-use-stamp")
      .semantics{stateDescription=if(useStamp)tr("Cachet demandé","Stamp requested","طُلب ختم") else tr("Sans cachet","No stamp","بلا ختم")}
      .toggleable(useStamp,enabled=!busy,role=Role.Checkbox,onValueChange={useStamp=it}),verticalAlignment=Alignment.CenterVertically){
      Checkbox(checked=useStamp,onCheckedChange=null,enabled=!busy)
      Text(tr("Joindre le cachet de l’entreprise, s’il est configuré","Include company stamp, if configured","إرفاق ختم الشركة إن كان مُعدًّا"),modifier=Modifier.padding(start=12.dp))
     }
    }
   },
   confirmButton={TextButton(enabled=!busy,onClick={signatureConfirmation=false;run{refreshSignature("logistics-sign",useStamp)}},modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp).testTag("bootik-logistics-sign-confirm")){Text(tr("Confirmer la signature","Confirm signature","تأكيد التوقيع"))}},
   dismissButton={TextButton(enabled=!busy,modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp),onClick={signatureConfirmation=false}){Text(tr("Annuler","Cancel","إلغاء"))}}
  )
  else AlertDialog(onDismissRequest={if(!busy)preview=null},title={Text(title,modifier=Modifier.semantics{heading()})},text={
   Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
     Text(tr("Non signé. Vous pouvez l’imprimer pour le signer à la main.","Unsigned. Print it to sign by hand.","غير موقّع. يمكنك طباعته للتوقيع يدويًا."),modifier=Modifier.testTag("bootik-logistics-unsigned"))
    if(signable)OutlinedButton(enabled=!busy,onClick={useStamp=false;signatureConfirmation=true},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("bootik-logistics-sign")){
     Text(tr("Signer dans BOOTIK","Sign in BOOTIK","التوقيع في BOOTIK"))
    }
   }
  },confirmButton={TextButton(enabled=!busy,onClick={export(outputDocument())},modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp).testTag("bootik-logistics-export")){Text(tr("Exporter en PDF","Export PDF","تصدير بصيغة PDF"))}},
   dismissButton={TextButton(enabled=!busy,modifier=Modifier.sizeIn(minWidth=48.dp,minHeight=48.dp),onClick={preview=null}){Text(tr("Fermer","Close","إغلاق"))}})
 }
}
private class DemoRow(val balanceId:String){
 val name="Riz "+balanceId
 val lot=""; val location=""; val available=5; val baseUnit="kg";val price=100
}
@Composable internal fun RowSample(){
 val page=0;val matches=List(12){DemoRow("row"+it)}
 var selected by remember{mutableStateOf("")}
 var quantity=""; var landedCost=""; var reason="";var setupCode="";var saleUnit=""
 val arabicUI=false; val english=false
 fun unitCaption(x:String)=x
 matches.drop(page*12).take(12).forEach{i->
  val active=selected==i.balanceId
  key(i.balanceId){
   Row(Modifier.fillMaxWidth().testTag("catalog-line-"+i.balanceId).heightIn(min=56.dp)
    .selectable(active,enabled=!busy,role=Role.RadioButton){
     if(selected!=i.balanceId){quantity="1";landedCost="";reason="";setupCode="";saleUnit="";selected=i.balanceId}
    }.tradeSelection(active).padding(vertical=8.dp)){
    RadioButton(active,null,enabled=!busy)
    Column(Modifier.weight(1f).padding(start=10.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
     Text(i.name,style=MaterialTheme.typography.titleMedium)
     if(i.lot.isNotBlank()&&i.lot!="null")Text(tr("Lot ","Lot ","دفعة ")+i.lot)
     if(i.location.isNotBlank())Text(i.location,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
     Text((if(arabicUI)"المخزون المتاح · " else if(english)"Available · " else "Stock disponible · ")+i.available.toBigDecimal().stripTrailingZeros().toPlainString()+" "+unitCaption(i.baseUnit),style=MaterialTheme.typography.bodySmall)
     Text(i.price.toString()+" FCFA",style=MaterialTheme.typography.titleSmall.copy(fontFeatureSettings="tnum"),color=MaterialTheme.colorScheme.primary)
    }
   }
   HorizontalDivider()
  }
 }
}
@Composable internal fun DraftSample(){
 val current=object{val attempted=true}
 var discard by remember{mutableStateOf(false)}
 fun perform(body:()->Unit)=body()
 fun save(value:String?)=mutation()
     if(current.attempted)TextButton(enabled=!busy,onClick={discard=true}){Text(t("Retirer la copie locale","Remove local copy","حذف النسخة المحلية"))}
     if(discard)AlertDialog(onDismissRequest={discard=false},title={Text(t("Retirer la copie locale ?","Remove local copy?","حذف النسخة المحلية؟"))},
      text={Text(t("Une proposition déjà reçue restera chez le promoteur. Vérifiez avec lui avant de la refaire.","The owner keeps any proposal already received. Check with them before recreating it.","يحتفظ المالك بأي مقترح استلمه. تحقّق معه قبل إعداده مجددًا."))},
      confirmButton={TextButton(onClick={discard=false;perform{save(null)}}){Text(t("Retirer","Remove","حذف"))}},
      dismissButton={TextButton(onClick={discard=false}){Text(t("Annuler","Cancel","إلغاء"))}})
}
private object Labels {
 fun tr(fr:String,en:String,ar:String="")=fr
 fun amount(j:JSONObject,key:String)=money(j.getString(key))
 fun money(x:String)=x+" FCFA"
}
private fun reportLabels()=Labels
private object BootikCatalogSearch { fun matches(s:String,q:String):Boolean=error("Search not exercised") }
@Composable internal fun ReportField(label:String,value:String,busy:Boolean,limit:Int,
    numeric:Boolean=false,multiline:Boolean=false,change:(String)->Unit){
    OutlinedTextField(value,{if(it.length<=limit)change(it)},modifier=Modifier.fillMaxWidth(),label={Text(label)},
        enabled=!busy,singleLine=!multiline,maxLines=if(multiline)5 else 1,
        keyboardOptions=KeyboardOptions(keyboardType=if(numeric)KeyboardType.Number else KeyboardType.Text))
}
@Composable internal fun ReportButton(label:String,enabled:Boolean,action:()->Unit){
    Button(modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),enabled=enabled,onClick=action){Text(label)}
}
@Composable internal fun <T> ReportPage(items:List<T>,busy:Boolean,content:@Composable (T)->Unit){
    val t=reportLabels()
    val ar=LocalBootikArabic.current
    var page by remember(items){mutableIntStateOf(0)}
    val size=8
    items.drop(page*size).take(size).forEach{content(it)}
    if(items.size>size){
        val total=(items.size+size-1)/size
        val spoken=if(ar)"الصفحة ${page+1} من $total" else t.tr("Page ${page+1} sur $total","Page ${page+1} of $total")
        val previous=if(ar)"السابق" else t.tr("Précédent","Previous")
        val next=if(ar)"التالي" else t.tr("Suivant","Next")
        val large=LocalDensity.current.fontScale>=1.25f
        if(large)Text(spoken,Modifier.semantics{liveRegion=LiveRegionMode.Polite})
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
            TextButton(enabled=!busy&&page>0,onClick={page--},modifier=Modifier.weight(1f).heightIn(min=48.dp)){Text(previous)}
            if(!large)Text("${page+1} / $total",Modifier.clearAndSetSemantics{liveRegion=LiveRegionMode.Polite;contentDescription=spoken})
            TextButton(enabled=!busy&&(page+1)*size<items.size,onClick={page++},modifier=Modifier.weight(1f).heightIn(min=48.dp)){Text(next)}
        }
    }
}
@Composable internal fun ReportPicker(title:String,options:List<Pair<String,String>>,selected:String,busy:Boolean,choose:(String)->Unit){
    val t=reportLabels()
    var expanded by remember{mutableStateOf(false)}
    var query by remember{mutableStateOf("")}
    val caption=options.firstOrNull{it.first==selected}?.second
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
        Text(title,style=MaterialTheme.typography.labelLarge)
        OutlinedButton(enabled=!busy&&options.isNotEmpty(),onClick={expanded=!expanded;query=""},
            modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=MaterialTheme.shapes.medium){
            Text(caption?:if(options.isEmpty())t.tr("Aucun choix disponible","No options available","لا توجد خيارات متاحة") else t.tr("Choisir","Select","اختيار"),Modifier.weight(1f))
            Text(if(expanded)"−" else "+",modifier=Modifier.clearAndSetSemantics{})
        }
        if(expanded&&options.isNotEmpty()){
            if(options.size>8)ReportField(t.tr("Rechercher","Search","بحث"),query,busy,120){query=it}
            val matches=if(query.isBlank())options else options.filter{BootikCatalogSearch.matches(it.second,query)}
            if(matches.isEmpty())Text(t.tr("Aucun résultat","No results","لا نتائج"))
            Column(Modifier.fillMaxWidth().selectableGroup()){
                ReportPage(matches,busy){(id,label)->
                    Row(Modifier.fillMaxWidth().heightIn(min=48.dp)
                        .selectable(id==selected,enabled=!busy,role=Role.RadioButton){
                            choose(id);expanded=false;query=""
                        }.padding(8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                        RadioButton(id==selected,null,enabled=!busy)
                        Text(label,style=MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable internal fun ContractSample(){
 val t=Labels
 val partner="Partenaire A"
 val offers=listOf(product())
 val served=true
 val live=mapOf("p" to JSONObject().put("available",true))
 fun submit(j:JSONObject)=mutation()
 Column{
        var selection by remember{mutableStateOf("")}
        ReportPicker(tr("Offre du distributeur","Distributor offer","عرض الموزّع"),offers.map{it.getString("id") to
            it.getString("display_name")+" · "+t.amount(it,"price_fcfa")+" / "+it.getString("base_unit_code")},selection,busy||!served){selection=it}
        val offer=offers.firstOrNull{it.getString("id")==selection}
        if(offer!=null)key(selection,offer.optString("price_fcfa")){
            val available=live[selection]?.optBoolean("available")==true
            if(!available)Text(tr("Offre indisponible. Actualisez le catalogue.","Offer unavailable. Refresh the catalogue.","العرض غير متاح. حدّث الكتالوج."))
            val matches=listOf(stock())
            var balance by remember{mutableStateOf("")}
            var minimum by remember{mutableStateOf("")}
            var target by remember{mutableStateOf("")}
            var confirm by remember{mutableStateOf(false)}
            if(matches.isEmpty())Text(tr("Aucun article local avec le même code-barres et la même unité.","No local item matches this barcode and unit.","لا يوجد صنف محلي بنفس الرمز الشريطي والوحدة."))
            ReportPicker(tr("Article à réapprovisionner","Item to replenish","الصنف المطلوب إعادة توريده"),matches.map{
                it.getString("balance_id") to it.getString("display_name")+" · "+it.getString("barcode")
            },balance,busy){balance=it}
            val item=matches.firstOrNull{it.optString("balance_id")==balance}
            val unit=offer.getString("base_unit_code")
            val price=offer.getString("price_fcfa")
            ReportField(tr("Seuil","Threshold","الحد")+" ($unit)",minimum,busy,8,true){minimum=it}
            ReportField(tr("Stock cible","Target stock","المخزون المستهدف")+" ($unit)",target,busy,8,true){target=it}
            val cap:Long?=if(minimum=="1" && target=="5")400L else null
            val ready=!busy&&item!=null&&available&&served&&cap!=null
            ReportButton(tr("Vérifier l’autorisation","Review authorization","التحقق من الإذن"),ready){confirm=true}
            if(confirm&&item!=null&&cap!=null){
                AlertDialog(onDismissRequest={confirm=false},title={Text(tr("Autoriser le réassort ?","Authorize replenishment?","السماح بإعادة التوريد؟"))},
                    text={Column(Modifier.verticalScroll(rememberScrollState())){
                        Text(partner+" · "+offer.getString("display_name"))
                        Text(item.getString("display_name")+" · "+item.getString("barcode"))
                        Text(tr("Seuil et cible · ","Threshold and target · ","الحد والهدف · ")+minimum+" → "+target+" "+unit)
                        Text(tr("Prix unitaire · ","Unit price · ","سعر الوحدة · ")+t.money(price))
                        Text(tr("Maximum par demande · ","Maximum per request · ","الحد الأقصى لكل طلب · ")+t.money(cap.toString()))
                        Text(tr("J’autorise l’envoi automatique de demandes à ce partenaire jusqu’à désactivation. Chaque demande nécessite son accord.",
                            "I authorize automatic requests to this partner until disabled. Each request requires their approval.","أسمح بإرسال طلبات تلقائية إلى هذا الشريك حتى إيقافها. يتطلب كل طلب موافقته."))
                    }},
                    dismissButton={TextButton(onClick={confirm=false}){Text(tr("Annuler","Cancel","إلغاء"))}},
                    confirmButton={TextButton(enabled=ready,onClick={
                        confirm=false
                        submit(JSONObject().put("kind","authorize").put("confirmed",true).put("balance_id",balance)
                            .put("exposure_id",selection).put("price_fcfa",price).put("minimum",minimum).put("target",target))
                    }){Text(tr("Autoriser l’envoi automatique","Authorize automatic requests","السماح بالإرسال التلقائي"))}})
            }
        }
    }
}
