package cm.naxa.bootik
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject

// Public UI samples only. No account system, credential or remote service.
class MainActivity: androidx.activity.ComponentActivity()
internal val LocalBootikEnglish=compositionLocalOf{false}
internal val LocalBootikArabic=compositionLocalOf{false}
internal fun arabicIntro(s:String)=s
internal data class Site(val id:String,val name:String)
internal data class BootikSession(val role:String="promoteur",val member:String="sample",val organization:String="demo",
    val token:String="fixture",val scopeStamp:String="scope",val functionCode:String?=null,
    val sites:List<Site> = listOf(Site("a","Site A"),Site("b","Site B"))){
    fun permits(id:String)=sites.any{it.id==id}
}
internal data class Route(val id:String,val label:String){
    fun caption(en:Boolean,arabic:Boolean)=label
}
internal object BootikWorkspacePolicy {
    fun visible(role:String,fn:String?)=listOf(Route("cash","Caisse"),Route("stock","Stock"))
}
@Composable internal fun BootikMultisiteSummary(api:BootikApi,session:BootikSession){error("Not part of this sample")}
internal class BootikApi {
    var reads=0
    var mode="all"
    suspend fun operation(user:BootikSession,site:String,operation:String,args:JSONObject):JSONObject {
        check(operation=="activities" && args.length()==0 && user.permits(site))
        reads++
        if(mode=="error")throw java.io.IOException()
        val rows=JSONArray()
        fun add(id:String,title:String,profile:String,group:String){
            rows.put(JSONObject().put("id",id).put("display_name",title)
                .put("profile_code",profile).put("universe_code",group))
        }
        if(mode!="empty") add("r","Atelier A","boutique","retailer")
        if(mode=="all") add("d","Dépôt B","gaz_energie","distributor")
        if(mode=="duplicate") add("r","Atelier B","boutique","retailer")
        return JSONObject().put("activities",rows)
    }
}
