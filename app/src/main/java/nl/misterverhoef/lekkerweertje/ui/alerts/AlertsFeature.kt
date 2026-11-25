package nl.misterverhoef.lekkerweertje.ui.alerts

import android.util.Xml
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.io.IOException

data class AlertCountry(val code: String, val label: String, val slug: String)
data class WeatherAlert(val id:String,val title:String,val event:String,val area:String,val severity:String,val certainty:String,val urgency:String,val sent:String,val effective:String,val onset:String,val expires:String,val description:String,val instruction:String,val link:String)
private val countries=listOf(AlertCountry("NL","Nederland","netherlands"),AlertCountry("BE","België","belgium"),AlertCountry("DE","Duitsland","germany"))

private class AlertRepository {
 private val client=OkHttpClient()
 suspend fun fetch(c:AlertCountry)=withContext(Dispatchers.IO){
  val request=Request.Builder().url("https://feeds.meteoalarm.org/feeds/meteoalarm-legacy-atom-"+c.slug).header("User-Agent","LekkerWeertje-Android/0.2").build()
  client.newCall(request).execute().use { response ->
   if(!response.isSuccessful) throw IOException("MeteoAlarm HTTP ${response.code()}")
   parse(response.body()?.string() ?: throw IOException("Lege feed"))
  }
 }
 private fun parse(xml:String):List<WeatherAlert>{
  val p=Xml.newPullParser().apply{setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES,true);setInput(StringReader(xml))}
  val list=mutableListOf<WeatherAlert>()
  var entryDepth=-1
  var fields:MutableMap<String,String>?=null
  var currentTag=""
  var href=""
  var e=p.eventType
  while(e!=XmlPullParser.END_DOCUMENT){
   when(e){
    XmlPullParser.START_TAG -> {
     val n=p.name.substringAfter(':').lowercase()
     if(n=="entry"){entryDepth=p.depth;fields=mutableMapOf();href=""}
     else if(fields!=null && p.depth>entryDepth){
      currentTag=n
      if(n=="link"){
       val h=p.getAttributeValue(null,"href")
       val typ=p.getAttributeValue(null,"type").orEmpty()
       if(h!=null&&(typ.contains("cap+xml")||href.isEmpty()))href=h
      }
     }
    }
    XmlPullParser.TEXT,XmlPullParser.CDSECT -> {
     if(fields!=null&&currentTag.isNotBlank()){
      val value=p.text?.trim().orEmpty()
      if(value.isNotEmpty()) fields!![currentTag]=(fields!![currentTag].orEmpty()+" "+value).trim()
     }
    }
    XmlPullParser.END_TAG -> {
     val n=p.name.substringAfter(':').lowercase()
     if(n=="entry"&&fields!=null&&p.depth==entryDepth){
      val m=fields!!
      val title=m["title"].orEmpty()
      val severity=m["severity"].orEmpty()
      if(title.isNotBlank()&&severity.lowercase()!="unknown"){
       list.add(WeatherAlert(m["identifier"]?:title,title,m["event"].orEmpty(),m["areadesc"].orEmpty(),severity,m["certainty"].orEmpty(),m["urgency"].orEmpty(),m["sent"].orEmpty(),m["effective"].orEmpty(),m["onset"].orEmpty(),m["expires"].orEmpty(),m["description"].orEmpty(),m["instruction"].orEmpty(),href))
      }
      fields=null;currentTag="";entryDepth=-1
     }else if(fields!=null&&p.depth>entryDepth){currentTag=""}
    }
   }
   e=p.next()
  }
  return list.distinctBy{it.id}.sortedByDescending{rank(it.severity)}
 }
 private fun rank(s:String)=when(s.lowercase()){"extreme"->4;"severe"->3;"moderate"->2;"minor"->1;else->0}
}

data class AlertsState(val country:AlertCountry=countries[0],val items:List<WeatherAlert> = emptyList(),val loading:Boolean=false,val error:String?=null,val refreshed:String?=null)
class AlertsViewModel:ViewModel(){
 private val repo=AlertRepository()
 private val flow=MutableStateFlow(AlertsState())
 val state=flow.asStateFlow()
 fun select(c:AlertCountry){if(flow.value.country.code==c.code)return;flow.value=flow.value.copy(country=c,items=emptyList(),error=null);refresh()}
 fun refresh(){val c=flow.value.country;viewModelScope.launch{flow.value=flow.value.copy(loading=true,error=null);try{val items=repo.fetch(c);flow.value=flow.value.copy(items=items,loading=false,refreshed=java.time.Instant.now().toString())}catch(e:Exception){flow.value=flow.value.copy(loading=false,error=e.message?: "Feed niet bereikbaar")}}}
}
private val subdued=Color(0xFFD0E7F7);private val aqua=Color(0xFF83D8FF)
@Composable fun AlertsScreen(vm:AlertsViewModel=viewModel()){
 val s by vm.state.collectAsState()
 LaunchedEffect(Unit){if(s.items.isEmpty()&&!s.loading&&s.error==null)vm.refresh()}
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Weerwaarschuwingen",fontSize=24.sp,fontWeight=FontWeight.Bold);Text("MeteoAlarm · officiële nationale bronnen",color=subdued,fontSize=12.sp)};IconButton(onClick=vm::refresh,enabled=!s.loading){Icon(Icons.Default.Refresh,"Verversen",tint=aqua)}}
  Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){countries.forEach{FilterChip(selected=s.country.code==it.code,onClick={vm.select(it)},label={Text(it.label)})}}
  AlertPanel{
   if(s.loading&&s.items.isEmpty())Row(verticalAlignment=Alignment.CenterVertically){CircularProgressIndicator(Modifier.size(20.dp),strokeWidth=2.dp);Spacer(Modifier.width(8.dp));Text("Feed ophalen…",color=subdued)}
   if(s.error!=null){Text("Waarschuwingen niet beschikbaar",fontWeight=FontWeight.Bold);Text(s.error?: "",color=subdued,fontSize=12.sp);TextButton(onClick=vm::refresh){Text("Opnieuw proberen")}}
   if(!s.loading&&s.error==null&&s.items.isEmpty())Text("Geen actieve waarschuwingen voor "+s.country.label,color=subdued)
   if(s.items.isNotEmpty()){Text(s.items.size.toString()+" waarschuwing(en)",color=aqua,fontWeight=FontWeight.SemiBold);s.items.forEach{AlertCard(it)}}
   Text("Opgehaald: "+(s.refreshed?.replace("T"," ")?.take(16)?: "—"),color=subdued,fontSize=10.sp)
  }
  AlertPanel{Text("Bron & disclaimer",fontWeight=FontWeight.SemiBold);Text("EUMETNET – MeteoAlarm, gebaseerd op waarschuwingen van nationale meteorologische diensten. Feedvertragingen zijn mogelijk. Controleer altijd de officiële bron; dit is geen vervanging van NL-Alert of andere officiële veiligheidskanalen.",color=subdued,fontSize=12.sp);Text("MeteoAlarm · meteoalarm.org · voorwaarden: meteoalarm.org/en/live/page/terms-and-conditions",color=aqua,fontSize=10.sp)}
  Spacer(Modifier.height(8.dp))
 }
}
@Composable private fun AlertCard(a:WeatherAlert){
 var open by remember{mutableStateOf(false)}
 val c=when(a.severity.lowercase()){"extreme"->Color(0xFFFF5964);"severe"->Color(0xFFFF9952);"moderate"->Color(0xFFFFD166);"minor"->aqua;else->Color.Gray}
 Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha=.055f)).border(1.dp,c.copy(alpha=.4f),RoundedCornerShape(18.dp)).padding(12.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(9.dp).clip(RoundedCornerShape(50)).background(c));Spacer(Modifier.width(7.dp));Text(a.severity.uppercase(),color=c,fontWeight=FontWeight.Bold,fontSize=11.sp);Spacer(Modifier.weight(1f));Text(a.expires.take(16).replace("T"," "),color=subdued,fontSize=10.sp)}
  Text(a.title,fontWeight=FontWeight.SemiBold,fontSize=16.sp,modifier=Modifier.padding(top=5.dp));Text(a.area,color=subdued,fontSize=12.sp);Text(a.event+" · "+a.certainty,color=subdued,fontSize=11.sp)
  TextButton(onClick={open=!open}){Text(if(open)"Verberg details" else "Details",color=aqua)}
  if(open){if(a.description.isNotBlank())Text(a.description,color=subdued,fontSize=12.sp);if(a.instruction.isNotBlank()){Text("Advies",fontWeight=FontWeight.SemiBold);Text(a.instruction,color=subdued,fontSize=12.sp)};Text("Geldig: "+a.effective+" – "+a.expires,color=subdued,fontSize=10.sp);Text("Uitgegeven: "+a.sent,color=subdued,fontSize=10.sp);if(a.link.isNotBlank())Text(a.link,color=aqua,fontSize=10.sp)}
 }
}
@Composable private fun AlertPanel(content:@Composable ColumnScope.()->Unit){Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.verticalGradient(listOf(Color.White.copy(alpha=.14f),Color.White.copy(alpha=.06f)))).border(1.dp,Color.White.copy(alpha=.18f),RoundedCornerShape(24.dp)).padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)}
