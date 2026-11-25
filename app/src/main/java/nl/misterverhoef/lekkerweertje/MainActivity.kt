package nl.misterverhoef.lekkerweertje

import android.os.Bundle
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalContext
import nl.misterverhoef.lekkerweertje.ui.weather.WeatherViewModel
import nl.misterverhoef.lekkerweertje.ui.weather.WeatherUiState
import nl.misterverhoef.lekkerweertje.ui.weather.ModelComparisonChart
import nl.misterverhoef.lekkerweertje.ui.radar.RadarScreen
import nl.misterverhoef.lekkerweertje.ui.alerts.AlertsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WeatherApp() }
    }
}

private val ocean = listOf(Color(0xFF075184), Color(0xFF07365D), Color(0xFF031B31))
private val glass = Color.White.copy(alpha = .10f)
private val edge = Color.White.copy(alpha = .18f)
private val tint = Color(0xFF83D8FF)
private val muted = Color(0xFFD0E7F7)

private enum class TemperatureUnit { Celsius, Fahrenheit }
private enum class WindUnit { Kmh, Mph, Ms }

private enum class Tab(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Weather("Weer", Icons.Default.Home), Models("Modellen", Icons.Default.BarChart),
    Radar("Radar", Icons.Default.Radar), Alerts("Alerts", Icons.Default.Warning), More("Meer", Icons.Default.MoreHoriz)
}

@Composable
private fun WeatherApp() {
    val vm: WeatherViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    fun locate() {
        val client = LocationServices.getFusedLocationProviderClient(context)
        try {
            client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, CancellationTokenSource().token)
                .addOnSuccessListener { location ->
                    if (location != null) vm.refresh(location.latitude, location.longitude, "Mijn locatie")
                    else vm.refresh(label = "Utrecht, NL")
                }
                .addOnFailureListener { vm.refresh(label = "Utrecht, NL") }
        } catch (_: SecurityException) { vm.refresh(label = "Utrecht, NL") }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { it }) locate()
    }
    val prefs = remember { context.getSharedPreferences("weather_settings", android.content.Context.MODE_PRIVATE) }
    val initialTemperatureUnit = if (prefs.getString("temperature", "c") == "f") TemperatureUnit.Fahrenheit else TemperatureUnit.Celsius
    var temperatureUnit by remember { mutableStateOf(initialTemperatureUnit) }
    var windUnit by remember { mutableStateOf(WindUnit.valueOf(prefs.getString("wind", "Kmh") ?: "Kmh")) }
    var tab by remember { mutableStateOf(Tab.Weather) }
    val city = state.locationLabel
    LaunchedEffect(Unit) { vm.refresh() }
    MaterialTheme(colorScheme = darkColorScheme(primary = tint, background = ocean.last(), surface = ocean[1])) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(ocean))) {
            Scaffold(containerColor = Color.Transparent, bottomBar = {
                Surface(color = glass, shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, edge), modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(Modifier.fillMaxWidth().padding(5.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Tab.entries.forEach { item ->
                            Column(Modifier.clip(RoundedCornerShape(16.dp)).background(if (tab == item) tint.copy(alpha = .18f) else Color.Transparent).clickable { tab = item }.padding(horizontal = 9.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(item.icon, null, tint = if (tab == item) tint else Color.White)
                                Text(item.title, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }) { padding ->
                Column(Modifier.fillMaxSize().padding(padding).statusBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("🌤️", fontSize = 25.sp)
                        Text("Lekker Weertje?", fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
                        IconButton(onClick = { tab = Tab.Alerts }) { Icon(Icons.Default.Notifications, "Waarschuwingen") }
                    }
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(50)).background(glass).border(1.dp, edge, RoundedCornerShape(50)).clickable {
                        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (fine || coarse) locate() else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                    }.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocationOn, null, tint = tint, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp)); Text(city); Text("  · tik voor mijn locatie", color = muted, fontSize = 11.sp)
                    }
                    when(tab) {
                        Tab.Weather -> Home(state, city, temperatureUnit, windUnit, onRefresh = { vm.refresh(label = city) })
                        Tab.Models -> ModelsPage(state.models, state.modelsLoading, temperatureUnit == TemperatureUnit.Fahrenheit)
                        Tab.Radar -> RadarScreen()
                        Tab.Alerts -> AlertsScreen()
                        Tab.More -> SettingsPage(
                            temperatureUnit = temperatureUnit,
                            windUnit = windUnit,
                            onTemperatureChange = { temperatureUnit = it; prefs.edit().putString("temperature", if (it == TemperatureUnit.Fahrenheit) "f" else "c").apply() },
                            onWindChange = { windUnit = it; prefs.edit().putString("wind", it.name).apply() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Home(state: WeatherUiState, city: String, temperatureUnit: TemperatureUnit, windUnit: WindUnit, onRefresh: () -> Unit) {
    val c = state.forecast?.current
    val h = state.forecast?.hourly
    val d = state.forecast?.daily
    val temp = c?.temperature?.let { formatTemp(it, temperatureUnit) } ?: "—"
    val feels = c?.apparentTemperature?.let { formatTemp(it, temperatureUnit) } ?: "—"
    val high = d?.maxTemperature?.firstOrNull()?.let { formatTemp(it, temperatureUnit) } ?: "—"
    val low = d?.minTemperature?.firstOrNull()?.let { formatTemp(it, temperatureUnit) } ?: "—"
    val rain = d?.precipitationProbabilityMax?.firstOrNull()?.let { "$it%" } ?: "—"
    val wind = c?.windSpeed?.let { formatWind(it, windUnit) } ?: "—"
    val desc = wmoText(c?.weatherCode)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if(state.loading && state.forecast == null) Glass { Text("Actueel weer ophalen…", color = muted); LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if(state.error != null && state.forecast == null) Glass { Text("Geen weerdata beschikbaar", fontWeight = FontWeight.Bold); Text(state.error ?: "", color = muted); TextButton(onClick = onRefresh) { Text("Opnieuw proberen") } }
        if(state.forecast != null) Text(
            if (state.usingCache) "Open-Meteo · opgeslagen ${formatSavedAt(state.lastUpdatedMillis)}"
            else "Open-Meteo · live ${formatSavedAt(state.lastUpdatedMillis)}",
            color = muted, fontSize = 11.sp
        )
        if (state.usingCache && state.error != null) Glass {
            Text("Geen verbinding · toont laatst opgeslagen weer", fontWeight = FontWeight.SemiBold)
            Text(state.error ?: "", color = muted, fontSize = 11.sp)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(temp, fontSize = 82.sp, fontWeight = FontWeight.Light)
                Text("Voelt als $feels", color = muted, fontSize = 17.sp)
                Text(desc, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                Text("Max $high   Min $low", color = muted)
            }
            Text(wmoEmoji(c?.weatherCode), fontSize = 75.sp)
        }
        Glass {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Metric(Icons.Default.Air, "Wind", wind, c?.windDirection?.let(::windDir) ?: "—")
                DividerGlass()
                Metric(Icons.Default.WaterDrop, "Neerslagkans", rain, c?.precipitation?.let { "%.1f mm".format(it) } ?: "—")
                DividerGlass()
                Metric(Icons.Default.Refresh, "Data", if(state.loading) "…" else if(state.usingCache) "Cache" else "Live", " ")
            }
        }
        Glass {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Weerservice", fontWeight = FontWeight.SemiBold); Text("Open-Meteo · forecast", color = muted, fontSize = 12.sp) }
                TextButton(onClick = onRefresh) { Text("Ververs") }
            }
        }
        Glass {
            Text("Komende uren", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(9.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (h?.time.orEmpty().take(8)).forEachIndexed { i, time ->
                    Column(Modifier.width(65.dp).clip(RoundedCornerShape(16.dp)).background(if(i==0) tint.copy(alpha=.16f) else Color.White.copy(alpha=.05f)).padding(vertical=9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(time.takeLast(5), fontSize=11.sp, color=muted)
                        Text(wmoEmoji(h?.weatherCode?.getOrNull(i)), fontSize=24.sp, modifier=Modifier.padding(vertical=6.dp))
                        Text(h?.temperature?.getOrNull(i)?.let { formatTemp(it, temperatureUnit) } ?: "—", fontWeight=FontWeight.Bold)
                        Text(h?.precipitationProbability?.getOrNull(i)?.let { "$it%" } ?: "—", fontSize=10.sp, color=muted)
                    }
                }
            }
        }
        Glass { Text("Vandaag", fontWeight = FontWeight.Bold); Text("$desc · maximale neerslagkans $rain", color = muted, fontSize = 13.sp) }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable private fun ModelsPage(models: List<nl.misterverhoef.lekkerweertje.ui.weather.ModelForecast>, loading: Boolean, fahrenheit: Boolean) {
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
  Text("Modelvergelijking",fontSize=24.sp,fontWeight=FontWeight.Bold)
  Text("Afzonderlijke runs voor dezelfde locatie. Verschillen zijn scenario's, geen zekerheid; offline tonen we opgeslagen data.",color=muted,fontSize=13.sp)
  if(loading) Glass { Text("Modeldata ophalen…",color=muted); LinearProgressIndicator(Modifier.fillMaxWidth()) }
  ModelComparisonChart(models, fahrenheit)
  models.forEach { model ->
   val current=model.forecast?.current?.temperature?.let { if (fahrenheit) formatTemp(it, TemperatureUnit.Fahrenheit) else formatTemp(it, TemperatureUnit.Celsius) } ?: "—"
   val high=model.forecast?.daily?.maxTemperature?.firstOrNull()?.let { if (fahrenheit) formatTemp(it, TemperatureUnit.Fahrenheit) else formatTemp(it, TemperatureUnit.Celsius) } ?: "—"
   val low=model.forecast?.daily?.minTemperature?.firstOrNull()?.let { if (fahrenheit) formatTemp(it, TemperatureUnit.Fahrenheit) else formatTemp(it, TemperatureUnit.Celsius) } ?: "—"
   val rain=model.forecast?.daily?.precipitationProbabilityMax?.firstOrNull()?.let { "$it%" } ?: "—"
   Glass {
    Text(model.title,fontSize=17.sp,fontWeight=FontWeight.SemiBold); Text(model.description,color=muted,fontSize=12.sp)
    Text(if(model.usingCache) "Opgeslagen · ${formatSavedAt(model.updatedAtMillis)}" else if(model.forecast != null) "Live · ${formatSavedAt(model.updatedAtMillis)}" else "—",color=muted,fontSize=10.sp)
    if(model.error!=null) Text(if(model.forecast != null && model.usingCache) "Live ophalen mislukt; opgeslagen waarden worden getoond." else "Niet beschikbaar: ${model.error}",color=muted,fontSize=11.sp)
    if(model.forecast!=null) Row(Modifier.fillMaxWidth().padding(top=8.dp),horizontalArrangement=Arrangement.SpaceBetween) {
     Column { Text("Nu",color=muted,fontSize=11.sp); Text(current,fontSize=22.sp,fontWeight=FontWeight.Bold) }
     Column { Text("Max / min",color=muted,fontSize=11.sp); Text("$high / $low",fontSize=18.sp,fontWeight=FontWeight.Medium) }
     Column { Text("Neerslag",color=muted,fontSize=11.sp); Text(rain,fontSize=18.sp,fontWeight=FontWeight.Medium) }
    }
   }
  }
  Glass { Text("Bron: Open-Meteo · modellen worden afzonderlijk opgevraagd. Modelnamen en beschikbaarheid kunnen wijzigen.",color=muted,fontSize=12.sp) }
 }
}
@Composable private fun SimplePage(title: String, body: String) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Glass { Text(body, color = muted) }
    }
}
@Composable private fun Glass(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.verticalGradient(listOf(Color.White.copy(alpha=.14f),Color.White.copy(alpha=.06f)))).border(1.dp,edge,RoundedCornerShape(24.dp)).padding(15.dp), content=content)
}
@Composable private fun RowScope.Metric(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, detail: String) {
    Column(Modifier.weight(1f), horizontalAlignment=Alignment.CenterHorizontally) {
        Icon(icon,null,tint=tint,modifier=Modifier.size(20.dp)); Text(label,color=muted,fontSize=11.sp); Text(value,fontWeight=FontWeight.Bold,fontSize=13.sp); Text(detail,color=muted,fontSize=10.sp)
    }
}
@Composable private fun DividerGlass() { Box(Modifier.width(1.dp).height(42.dp).background(edge)) }
private fun wmoText(code: Int?): String = when(code) {
    0 -> "Helder"; 1 -> "Overwegend helder"; 2 -> "Half bewolkt"; 3 -> "Bewolkt"; 45,48 -> "Mist"
    51,53,55 -> "Motregen"; 56,57 -> "IJzelmotregen"; 61,63,65 -> "Regen"; 66,67 -> "IJzel"
    71,73,75,77 -> "Sneeuw"; 80,81,82 -> "Regenbuien"; 85,86 -> "Sneeuwbuien"; 95,96,99 -> "Onweer"; else -> "Weer"
}
private fun wmoEmoji(code: Int?): String = when(code) {
    0 -> "☀️"; 1,2 -> "🌤️"; 3 -> "☁️"; 45,48 -> "🌫️"; 51,53,55,56,57 -> "🌦️"
    61,63,65,66,67,80,81,82 -> "🌧️"; 71,73,75,77,85,86 -> "🌨️"; 95,96,99 -> "⛈️"; else -> "🌡️"
}
private fun formatSavedAt(millis: Long?): String = millis?.let {
    java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())
        .format(java.time.format.DateTimeFormatter.ofPattern("d MMM · HH:mm", java.util.Locale.getDefault()))
} ?: "—"
private fun formatTemp(celsius: Double, unit: TemperatureUnit): String =
    if (unit == TemperatureUnit.Fahrenheit) "${((celsius * 9 / 5) + 32).roundToInt()}°F" else "${celsius.roundToInt()}°C"
private fun formatWind(kmh: Double, unit: WindUnit): String = when (unit) {
    WindUnit.Kmh -> "${kmh.roundToInt()} km/u"
    WindUnit.Ms -> "%.1f m/s".format(java.util.Locale.getDefault(), kmh / 3.6)
    WindUnit.Mph -> "%.1f mph".format(java.util.Locale.getDefault(), kmh / 1.609344)
}
@Composable private fun SettingsPage(temperatureUnit: TemperatureUnit, windUnit: WindUnit, onTemperatureChange: (TemperatureUnit) -> Unit, onWindChange: (WindUnit) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Instellingen", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Glass {
            Text("Temperatuur", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(TemperatureUnit.Celsius, TemperatureUnit.Fahrenheit).forEach { unit ->
                    FilterChip(selected = temperatureUnit == unit, onClick = { onTemperatureChange(unit) }, label = { Text(if (unit == TemperatureUnit.Celsius) "Celsius (°C)" else "Fahrenheit (°F)") })
                }
            }
            Text("De instelling geldt voor het weer, modelkaarten en de temperatuurvergelijking.", color = muted, fontSize = 12.sp)
        }
        Glass {
            Text("Windsnelheid", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WindUnit.entries.forEach { unit ->
                    FilterChip(selected = windUnit == unit, onClick = { onWindChange(unit) }, label = { Text(when(unit) { WindUnit.Kmh -> "km/u"; WindUnit.Ms -> "m/s"; WindUnit.Mph -> "mph" }) })
                }
            }
        }
        Glass {
            Text("Locatie & privacy", fontWeight = FontWeight.SemiBold)
            Text("Locatiecoördinaten worden gebruikt door weerproviders om lokale voorspellingen op te halen. Lekker Weertje heeft geen eigen server of account.", color = muted, fontSize = 12.sp)
        }
        Glass {
            Text("Databronnen", fontWeight = FontWeight.SemiBold)
            Text("Verwachting en weermodeldata: Open-Meteo. Radar/nowcast: KNMI. Waarschuwingen: MeteoAlarm.", color = muted, fontSize = 12.sp)
            Text("Gegevens kunnen vertraagd of onvolledig zijn. Gebruik officiële kanalen voor veiligheidswaarschuwingen.", color = muted, fontSize = 12.sp)
        }
        Glass {
            Text("Lekker Weertje?", fontWeight = FontWeight.SemiBold)
            Text("Android · experimentele MVP", color = muted, fontSize = 12.sp)
        }
    }
}
private fun windDir(deg:Int):String = listOf("N","NO","O","ZO","Z","ZW","W","NW")[((deg+22.5)/45).toInt()%8]
