package nl.misterverhoef.lekkerweertje.ui.alerts

import android.util.Xml
import android.app.Application
import androidx.lifecycle.AndroidViewModel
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.io.IOException

data class AlertCountry(val code: String, val label: String, val slug: String)
data class WeatherAlert(val id:String,val title:String,val event:String,val area:String,val severity:String,val certainty:String,val urgency:String,val sent:String,val effective:String,val onset:String,val expires:String,val description:String,val instruction:String,val link:String,val countryCode:String="")
private val countries=listOf(AlertCountry("NL","Nederland","netherlands"),AlertCountry("BE","België","belgium"),AlertCountry("DE","Duitsland","germany"))

private class AlertRepository {
 private val client=OkHttpClient.Builder().connectTimeout(12,java.util.concurrent.TimeUnit.SECONDS).readTimeout(20,java.util.concurrent.TimeUnit.SECONDS).writeTimeout(20,java.util.concurrent.TimeUnit.SECONDS).build()
 suspend fun fetch(c:AlertCountry)=withContext(Dispatchers.IO){
  val request=Request.Builder().url("https://feeds.meteoalarm.org/feeds/meteoalarm-legacy-atom-"+c.slug).header("User-Agent","LekkerWeertje-Android/0.2").build()
  client.newCall(request).execute().use { response ->
   if(!response.isSuccessful) throw IOException("MeteoAlarm HTTP ${response.code}")
   parse(response.body?.string() ?: throw IOException("Lege feed"))
  }
 }
 private fun parse(xml:String):List<WeatherAlert> = AlertParsing.parseFeed(xml)
}

data class AlertsState(val selectedCodes:Set<String> = setOf("NL"),val items:List<WeatherAlert> = emptyList(),val loading:Boolean=false,val error:String?=null,val refreshed:String?=null)
class AlertsViewModel(application:Application):AndroidViewModel(application){
 private val repo=AlertRepository()
 private val prefs=application.getSharedPreferences("weather_settings",Application.MODE_PRIVATE)
 private val storedCountryPreference = prefs.all["alert_countries"]
 private val saved = normalizeAlertCountryCodes(storedCountryPreference, countries.map { it.code }.toSet())
 private val flow=MutableStateFlow(AlertsState(selectedCodes=saved))
 val state=flow.asStateFlow()
 private var refreshJob: Job? = null
 private var refreshGeneration = 0

 init {
  // Repair malformed or obsolete values so future reads always see a valid String set.
  if (storedCountryPreference != saved) {
   prefs.edit().putStringSet("alert_countries", saved).apply()
  }
 }

 fun toggle(c:AlertCountry){
  val selected=flow.value.selectedCodes.toMutableSet()
  if(c.code in selected){if(selected.size==1)return;selected.remove(c.code)}else selected.add(c.code)
  flow.value=flow.value.copy(selectedCodes=selected,items=emptyList(),error=null)
  prefs.edit().putStringSet("alert_countries",selected).apply()
  refresh()
 }

 fun refresh(){
  val selected=countries.filter{it.code in flow.value.selectedCodes}
  val requestId=++refreshGeneration
  refreshJob?.cancel()
  refreshJob=viewModelScope.launch{
   flow.value=flow.value.copy(loading=true,error=null)
   try{
    val all=mutableListOf<WeatherAlert>()
    val errors=mutableListOf<String>()
    val failedCountryCodes=mutableSetOf<String>()
    selected.forEach{country->
     try{
      all+=repo.fetch(country).map{it.copy(countryCode=country.code)}
     }catch(e:CancellationException){
      throw e
     }catch(e:Exception){
      failedCountryCodes+=country.code
      errors+=country.label+": "+(e.message?: "Feed niet bereikbaar")
     }
    }
    if(requestId!=refreshGeneration)return@launch
    val allFeedsSucceeded=failedCountryCodes.isEmpty()
    flow.value=flow.value.copy(
     items=mergeAlertFeedResults(flow.value.items, all, failedCountryCodes),
     loading=false,
     error=errors.takeIf{it.isNotEmpty()}?.joinToString("\n"),
     refreshed=if(allFeedsSucceeded)java.time.Instant.now().toString() else flow.value.refreshed
    )
   }catch(e:CancellationException){
    throw e
   }catch(e:Exception){
    if(requestId==refreshGeneration)flow.value=flow.value.copy(loading=false,error=e.message?: "Feeds niet bereikbaar")
   }
  }
 }
}
private val subdued=Color(0xFFD0E7F7);private val aqua=Color(0xFF83D8FF)
@Composable fun AlertsScreen(vm:AlertsViewModel=viewModel()){
 val s by vm.state.collectAsState()
 var clockNowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
 LaunchedEffect(Unit) {
  while (true) {
   delay(60_000L)
   clockNowMillis = System.currentTimeMillis()
  }
 }
 LaunchedEffect(Unit){if(s.items.isEmpty()&&!s.loading&&s.error==null)vm.refresh()}
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("Weerwaarschuwingen",fontSize=24.sp,fontWeight=FontWeight.Bold);Text("MeteoAlarm · officiële nationale bronnen",color=subdued,fontSize=12.sp)};IconButton(onClick=vm::refresh,enabled=!s.loading){Icon(Icons.Default.Refresh,"Verversen",tint=aqua)}}
  Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){countries.forEach{FilterChip(selected=it.code in s.selectedCodes,onClick={vm.toggle(it)},label={Text(it.label)})}}
  AlertPanel{
   if(s.loading&&s.items.isEmpty())Row(verticalAlignment=Alignment.CenterVertically){CircularProgressIndicator(Modifier.size(20.dp),strokeWidth=2.dp);Spacer(Modifier.width(8.dp));Text("Feed ophalen…",color=subdued)}
   if(s.error!=null){Text(if(s.items.isEmpty())"Waarschuwingen niet beschikbaar" else "Niet alle feeds konden worden opgehaald; laatst bekende waarschuwingen blijven staan",fontWeight=FontWeight.Bold);Text(s.error?: "",color=subdued,fontSize=12.sp);TextButton(onClick=vm::refresh){Text("Opnieuw proberen")}}
   if(!s.loading&&s.items.isEmpty()&&s.error==null)Text("Geen actieve waarschuwingen voor de geselecteerde landen",color=subdued)
   if(s.items.isNotEmpty()){Text(s.items.size.toString()+" waarschuwing(en)",color=aqua,fontWeight=FontWeight.SemiBold);s.items.forEach{AlertCard(it)}}
   Text("Laatste volledige update (lokale tijd): "+formatAlertDateTime(s.refreshed ?: ""),color=subdued,fontSize=10.sp)
   if(isAlertFeedStale(s.refreshed, clockNowMillis)) Text("Feedset mogelijk verouderd · laatste volledige update is meer dan 30 minuten geleden",color=Color(0xFFFFD166),fontSize=11.sp)
  }
  AlertPanel{Text("Bron & disclaimer",fontWeight=FontWeight.SemiBold);Text("EUMETNET – MeteoAlarm, gebaseerd op waarschuwingen van nationale meteorologische diensten. Feedvertragingen zijn mogelijk. Controleer altijd de officiële bron; dit is geen vervanging van NL-Alert of andere officiële veiligheidskanalen.",color=subdued,fontSize=12.sp);Text("MeteoAlarm · meteoalarm.org · voorwaarden: meteoalarm.org/en/live/page/terms-and-conditions",color=aqua,fontSize=10.sp)}
  Spacer(Modifier.height(8.dp))
 }
}
@Composable private fun AlertCard(a:WeatherAlert){
 var open by remember{mutableStateOf(false)}
 val uriHandler = LocalUriHandler.current
 val c=when(AlertParsing.severityRank(a.severity)){4->Color(0xFFFF5964);3->Color(0xFFFF9952);2->Color(0xFFFFD166);1->aqua;else->Color.Gray}
 Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha=.055f)).border(1.dp,c.copy(alpha=.4f),RoundedCornerShape(18.dp)).padding(12.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(9.dp).clip(RoundedCornerShape(50)).background(c));Spacer(Modifier.width(7.dp));Text(AlertParsing.severityLabel(a.severity),color=c,fontWeight=FontWeight.Bold,fontSize=11.sp);Spacer(Modifier.weight(1f));Text("Verloopt: "+formatAlertDateTime(a.expires),color=subdued,fontSize=10.sp)}
  Text(a.title,fontWeight=FontWeight.SemiBold,fontSize=16.sp,modifier=Modifier.padding(top=5.dp));Text((countries.firstOrNull{it.code==a.countryCode}?.label?.let{"$it · "}?: "")+a.area,color=subdued,fontSize=12.sp);Text(a.event+" · "+a.certainty,color=subdued,fontSize=11.sp)
  TextButton(onClick={open=!open}){Text(if(open)"Verberg details" else "Details",color=aqua)}
  if(open){if(a.description.isNotBlank())Text(a.description,color=subdued,fontSize=12.sp);if(a.instruction.isNotBlank()){Text("Advies",fontWeight=FontWeight.SemiBold);Text(a.instruction,color=subdued,fontSize=12.sp)};Text("Geldig: "+formatAlertDateTime(a.effective)+" – "+formatAlertDateTime(a.expires),color=subdued,fontSize=10.sp);Text("Uitgegeven: "+formatAlertDateTime(a.sent)+" (lokale tijd)",color=subdued,fontSize=10.sp);safeAlertLink(a.link)?.let { safeLink -> TextButton(onClick={runCatching { uriHandler.openUri(safeLink) }}) { Text("Open officiële waarschuwing",color=aqua) } }}
 }
}
@Composable private fun AlertPanel(content:@Composable ColumnScope.()->Unit){Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.verticalGradient(listOf(Color.White.copy(alpha=.14f),Color.White.copy(alpha=.06f)))).border(1.dp,Color.White.copy(alpha=.18f),RoundedCornerShape(24.dp)).padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content)}
