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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.selectable
import nl.misterverhoef.lekkerweertje.ui.locations.LocationPickerDialog
import nl.misterverhoef.lekkerweertje.ui.locations.LocationViewModel
import nl.misterverhoef.lekkerweertje.ui.weather.WeatherViewModel
import nl.misterverhoef.lekkerweertje.ui.weather.dailyForecastLabel
import nl.misterverhoef.lekkerweertje.ui.weather.nextHourlyIndices
import nl.misterverhoef.lekkerweertje.ui.weather.WeatherUiState
import nl.misterverhoef.lekkerweertje.ui.weather.ModelComparisonChart
import nl.misterverhoef.lekkerweertje.ui.weather.HourlyModelComparisonChart
import nl.misterverhoef.lekkerweertje.ui.weather.HourlyPrecipitationComparisonChart
import nl.misterverhoef.lekkerweertje.ui.weather.HourlyWindComparisonChart
import nl.misterverhoef.lekkerweertje.ui.weather.formatCurrentPrecipitation
import nl.misterverhoef.lekkerweertje.ui.radar.RadarScreen
import nl.misterverhoef.lekkerweertje.ui.radar.RadarPreviewCard
import nl.misterverhoef.lekkerweertje.ui.alerts.AlertsScreen
import nl.misterverhoef.lekkerweertje.data.radar.KnmiApiKeyVault
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WeatherApp() }
    }
}

/** Uses safe defaults when persisted unit preferences are missing or malformed. */
internal fun parseWindUnitPreference(value: Any?): WindUnit =
    (value as? String)?.trim()?.let { storedValue ->
        WindUnit.entries.firstOrNull { it.name.equals(storedValue, ignoreCase = true) }
    } ?: WindUnit.Beaufort

internal fun parseTemperatureUnitPreference(value: Any?): TemperatureUnit =
    if ((value as? String)?.trim().equals("f", ignoreCase = true)) {
        TemperatureUnit.Fahrenheit
    } else {
        TemperatureUnit.Celsius
    }

private val ocean = listOf(Color(0xFF075184), Color(0xFF07365D), Color(0xFF031B31))
private val glass = Color.White.copy(alpha = .10f)
private val edge = Color.White.copy(alpha = .18f)
private val tint = Color(0xFF83D8FF)
private val muted = Color(0xFFD0E7F7)


private enum class Tab(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Weather("Weer", Icons.Default.Home), Models("Modellen", Icons.Default.BarChart),
    Radar("Radar", Icons.Default.Radar), Alerts("Alerts", Icons.Default.Warning), More("Meer", Icons.Default.MoreHoriz)
}

@Composable
private fun WeatherApp() {
    val vm: WeatherViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val locationVm: LocationViewModel = viewModel()
    val locationState by locationVm.state.collectAsStateWithLifecycle()
    var showLocationPicker by remember { mutableStateOf(false) }
    val context = LocalContext.current
    fun locate() {
        val client = LocationServices.getFusedLocationProviderClient(context)
        try {
            client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, CancellationTokenSource().token)
                .addOnSuccessListener { location ->
                    if (location != null) vm.refresh(location.latitude, location.longitude, "Mijn locatie")
                    else vm.refresh(52.0907, 5.1214, "Utrecht, NL")
                }
                .addOnFailureListener { vm.refresh(52.0907, 5.1214, "Utrecht, NL") }
        } catch (_: SecurityException) { vm.refresh(52.0907, 5.1214, "Utrecht, NL") }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { it }) locate()
    }
    fun requestLocation() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) locate()
        else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
    }
    val prefs = remember { context.getSharedPreferences("weather_settings", android.content.Context.MODE_PRIVATE) }
    val initialTemperatureUnit = parseTemperatureUnitPreference(prefs.all["temperature"])
    var temperatureUnit by remember { mutableStateOf(initialTemperatureUnit) }
    var windUnit by remember { mutableStateOf(parseWindUnitPreference(prefs.all["wind"])) }
    var knmiKeyInput by remember { mutableStateOf(KnmiApiKeyVault.get(context).orEmpty()) }
    var knmiKeySaved by remember { mutableStateOf(KnmiApiKeyVault.get(context) != null) }
    var knmiKeyStatus by remember { mutableStateOf<String?>(null) }
    val keyCheckScope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(Tab.Weather) }
    val city = state.locationLabel
    LaunchedEffect(Unit) { vm.refresh() }
    MaterialTheme(colorScheme = darkColorScheme(primary = tint, background = ocean.last(), surface = ocean[1])) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(ocean))) {
            Scaffold(containerColor = Color.Transparent, contentColor = Color.White, bottomBar = {
                Surface(color = glass, shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, edge), modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    NavigationBar(
                        containerColor = Color.Transparent,
                        contentColor = Color.White,
                        tonalElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Tab.entries.forEach { item ->
                            NavigationBarItem(
                                selected = tab == item,
                                onClick = { tab = item },
                                icon = { Icon(item.icon, contentDescription = null) },
                                label = { Text(item.title) },
                                alwaysShowLabel = true,
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = tint,
                                    selectedTextColor = tint,
                                    indicatorColor = tint.copy(alpha = .18f),
                                    unselectedIconColor = Color.White,
                                    unselectedTextColor = muted
                                )
                            )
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
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.weight(1f).clip(RoundedCornerShape(50)).background(glass).border(1.dp, edge, RoundedCornerShape(50))
                                .clickable(role = Role.Button) { showLocationPicker = true }
                                .semantics { contentDescription = "Locatie: $city. Tik om een plaats te zoeken of favorieten te kiezen." }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.LocationOn, null, tint = tint, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp)); Text(city, modifier = Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis); Text(" · Zoek", color = muted, fontSize = 11.sp, maxLines = 1, softWrap = false)
                        }
                        IconButton(onClick = { requestLocation() }) {
                            Icon(Icons.Default.MyLocation, contentDescription = "Gebruik mijn huidige locatie", tint = tint)
                        }
                    }
                    if (showLocationPicker) LocationPickerDialog(
                        state = locationState,
                        onSearch = locationVm::search,
                        onSelect = { place ->
                            showLocationPicker = false
                            vm.refresh(place.latitude, place.longitude, place.displayLabel())
                        },
                        onToggleFavorite = locationVm::toggleFavorite,
                        onRemoveFavorite = locationVm::removeFavorite,
                        onCurrentLocation = { showLocationPicker = false; requestLocation() },
                        onDismiss = { showLocationPicker = false }
                    )
                    when(tab) {
                        Tab.Weather -> Home(state, city, temperatureUnit, windUnit, onRefresh = { vm.refresh(label = city) }, onOpenRadar = { tab = Tab.Radar })
                        Tab.Models -> ModelsPage(state.models, state.modelsLoading, temperatureUnit == TemperatureUnit.Fahrenheit, windUnit, vm::setModelEnabled, vm::refreshSelectedModels)
                        Tab.Radar -> RadarScreen()
                        Tab.Alerts -> AlertsScreen()
                        Tab.More -> SettingsPage(
                            temperatureUnit = temperatureUnit,
                            windUnit = windUnit,
                            onTemperatureChange = { temperatureUnit = it; prefs.edit().putString("temperature", if (it == TemperatureUnit.Fahrenheit) "f" else "c").apply() },
                            onWindChange = { windUnit = it; prefs.edit().putString("wind", it.name).apply() },
                            knmiApiKey = knmiKeyInput,
                            keySaved = knmiKeySaved,
                            keyStatus = knmiKeyStatus,
                            onKnmiApiKeyChange = { knmiKeyInput = it },
                            onDeleteKnmiApiKey = { KnmiApiKeyVault.save(context, ""); knmiKeyInput = ""; knmiKeySaved = false; knmiKeyStatus = "Key verwijderd." },
                            onSaveKnmiApiKey = {
                                knmiKeyStatus = "Key controleren bij KNMI…"
                                keyCheckScope.launch {
                                    val result = kotlinx.coroutines.withContext(Dispatchers.IO) { KnmiApiKeyVault.validate(context, knmiKeyInput) }
                                    if (result == null) {
                                        kotlinx.coroutines.withContext(Dispatchers.IO) { KnmiApiKeyVault.save(context, knmiKeyInput) }
                                        knmiKeySaved = true
                                        knmiKeyStatus = "KNMI-key geldig; veilig opgeslagen."
                                    } else {
                                        knmiKeySaved = false
                                        knmiKeyStatus = result
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Home(state: WeatherUiState, city: String, temperatureUnit: TemperatureUnit, windUnit: WindUnit, onRefresh: () -> Unit, onOpenRadar: () -> Unit) {
    val c = state.forecast?.current
    val h = state.forecast?.hourly
    val d = state.forecast?.daily
    val temp = c?.temperature?.let { formatTemp(it, temperatureUnit) } ?: "—"
    val feels = c?.apparentTemperature?.let { formatTemp(it, temperatureUnit) } ?: "—"
    val high = d?.maxTemperature?.firstOrNull()?.let { formatTemp(it, temperatureUnit) } ?: "—"
    val low = d?.minTemperature?.firstOrNull()?.let { formatTemp(it, temperatureUnit) } ?: "—"
    val rain = formatPrecipitationProbability(d?.precipitationProbabilityMax?.firstOrNull())
    val wind = c?.windSpeed?.let { formatWind(it, windUnit) } ?: "—"
    val humidity = formatRelativeHumidity(c?.relativeHumidity)
    val desc = wmoText(c?.weatherCode)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if(state.loading && state.forecast == null) Glass { Text("Actueel weer ophalen…", color = muted); LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if(state.error != null && state.forecast == null) Glass { Text("Geen weerdata beschikbaar", fontWeight = FontWeight.Bold); Text(state.error ?: "", color = muted); TextButton(onClick = onRefresh) { Text("Opnieuw proberen") } }
        if(state.forecast != null) Text(
            if (state.usingCache) "Open-Meteo · opgeslagen ${formatSavedAt(state.lastUpdatedMillis)} (${formatDataAge(state.lastUpdatedMillis)})"
            else "Open-Meteo · live ${formatSavedAt(state.lastUpdatedMillis)} (${formatDataAge(state.lastUpdatedMillis)})",
            color = muted, fontSize = 11.sp
        )
        if (state.usingCache && state.error != null) Glass {
            Text("Geen verbinding · toont laatst opgeslagen weer", fontWeight = FontWeight.SemiBold)
            Text(state.error ?: "", color = muted, fontSize = 11.sp)
        }
        WeatherHero {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("HET WEER NU", color = tint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(temp, fontSize = 76.sp, fontWeight = FontWeight.Light, lineHeight = 78.sp)
                    Text(desc, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text("Voelt als $feels", color = muted, fontSize = 14.sp)
                    Text("↑ $high   ·   ↓ $low", color = muted, fontSize = 13.sp)
                }
                WeatherConditionIcon(c?.weatherCode, size = 78.dp)
            }
        }
        RadarPreviewCard(onOpenRadar = onOpenRadar)
        Glass {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Metric(Icons.Default.Air, "Wind", wind, formatWindDirection(c?.windDirection))
                    DividerGlass()
                    Metric(Icons.Default.WaterDrop, "Neerslagkans", rain, formatCurrentPrecipitation(c?.precipitation))
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(edge))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Metric(Icons.Default.WaterDrop, "Vocht", humidity, "Relatieve luchtvochtigheid")
                    DividerGlass()
                    Metric(Icons.Default.Refresh, "Data", if(state.loading) "…" else if(state.usingCache) "Cache" else "Live", " ")
                }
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
                val visibleHourlyIndices = nextHourlyIndices(h?.time.orEmpty(), state.forecast?.timezone)
                visibleHourlyIndices.forEach { i ->
                    val time = h?.time?.getOrNull(i) ?: return@forEach
                    Column(Modifier.width(65.dp).clip(RoundedCornerShape(16.dp)).background(if(i==0) tint.copy(alpha=.16f) else Color.White.copy(alpha=.05f)).semantics(mergeDescendants = true) {
                        contentDescription = "Om ${time.takeLast(5)}: ${wmoText(h?.weatherCode?.getOrNull(i))}, ${h?.temperature?.getOrNull(i)?.let { formatTemp(it, temperatureUnit) } ?: "geen temperatuur"}, neerslagkans ${formatPrecipitationProbability(h?.precipitationProbability?.getOrNull(i))}"
                    }.padding(vertical=9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(time.takeLast(5), fontSize=11.sp, color=muted)
                        WeatherConditionIcon(h?.weatherCode?.getOrNull(i), size = 24.dp, modifier = Modifier.padding(vertical=6.dp))
                        Text(h?.temperature?.getOrNull(i)?.let { formatTemp(it, temperatureUnit) } ?: "—", fontWeight=FontWeight.Bold)
                        Text(formatPrecipitationProbability(h?.precipitationProbability?.getOrNull(i)), fontSize=10.sp, color=muted)
                    }
                }
            }
        }
        Glass { Text("Vandaag", fontWeight = FontWeight.Bold); Text("$desc · maximale neerslagkans $rain", color = muted, fontSize = 13.sp) }
        DailyForecastStrip(d, temperatureUnit)
        Spacer(Modifier.height(8.dp))
    }
}


@Composable
private fun DailyForecastStrip(daily: nl.misterverhoef.lekkerweertje.data.weather.DailyWeather?, temperatureUnit: TemperatureUnit) {
    val days = daily?.time.orEmpty()
    if (days.isEmpty()) return
    Glass {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("5-daagse verwachting", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text("Morgen en overmorgen uitgelicht · dagtemperaturen", color = muted, fontSize = 12.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                days.take(5).forEachIndexed { index, date ->
                    val label = nl.misterverhoef.lekkerweertje.ui.weather.dailyForecastLabel(index, date)
                    val max = daily?.maxTemperature?.getOrNull(index)?.let { formatTemp(it, temperatureUnit) } ?: "—"
                    val min = daily?.minTemperature?.getOrNull(index)?.let { formatTemp(it, temperatureUnit) } ?: "—"
                    val rain = formatPrecipitationProbability(daily?.precipitationProbabilityMax?.getOrNull(index))
                    val featured = index == 1 || index == 2
                    Column(
                        Modifier.width(if (featured) 94.dp else 76.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (featured) tint.copy(alpha = .14f) else Color.White.copy(alpha = .045f))
                            .border(if (featured) 1.dp else 0.dp, if (featured) tint.copy(alpha = .45f) else Color.Transparent, RoundedCornerShape(16.dp))
                            .padding(vertical = 10.dp, horizontal = 6.dp)
                            .semantics(mergeDescendants = true) {
                                contentDescription = nl.misterverhoef.lekkerweertje.ui.weather.dailyForecastAccessibilityLabel(label, max, min, rain)
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(if (index == 0) "Vandaag" else label.replaceFirstChar { it.uppercase() }, fontSize = 11.sp, color = if (featured) tint else muted, fontWeight = FontWeight.SemiBold)
                        WeatherConditionIcon(daily?.weatherCode?.getOrNull(index), size = if (featured) 30.dp else 24.dp)
                        Text(max, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(min, color = muted, fontSize = 12.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.WaterDrop, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
                            Text(rain, color = muted, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun ModelsPage(
    models: List<nl.misterverhoef.lekkerweertje.ui.weather.ModelForecast>,
    loading: Boolean,
    fahrenheit: Boolean,
    windUnit: WindUnit,
    onModelEnabled: (String, Boolean) -> Unit,
    onRefreshModels: () -> Unit
) {
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
  Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
   Text("Modelvergelijking",fontSize=24.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
   IconButton(onClick=onRefreshModels, enabled=!loading) { Icon(Icons.Default.Refresh, contentDescription="Ververs geselecteerde modellen") }
  }
  Text("Vergelijk de runs die je nodig hebt. Uitgeschakelde modellen worden niet opgevraagd, wat dataverkeer en API-gebruik bespaart.",color=muted,fontSize=13.sp)
  Glass {
   Text("Actieve modellen",fontWeight=FontWeight.SemiBold)
   Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
    models.forEach { model ->
     FilterChip(
      selected=model.selected,
      onClick={onModelEnabled(model.id,!model.selected)},
      enabled=!(model.selected && models.count { it.selected } <= 1),
      label={Text(if(model.title.startsWith("KNMI")) "KNMI" else model.title.substringBefore(" "),fontSize=11.sp)},
      modifier=Modifier.heightIn(min=48.dp)
     )
    }
   }
   Text("Minstens één model blijft actief. Je keuze wordt op dit apparaat bewaard.",color=muted,fontSize=11.sp)
  }
  val activeModels=models.filter { it.selected }
  val freshCount=activeModels.count { it.forecast!=null && !it.usingCache }
  val cachedCount=activeModels.count { it.forecast!=null && it.usingCache }
  val unavailableCount=activeModels.count { it.forecast==null && it.error!=null }
  val pendingCount=activeModels.count { it.forecast==null && it.error==null }
  Glass {
   Text("Datastatus",fontWeight=FontWeight.SemiBold)
   Text("$freshCount van ${activeModels.size} geselecteerde modellen live",fontSize=14.sp,fontWeight=FontWeight.Medium)
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
    Column(Modifier.weight(1f)) { Text("Live",color=muted,fontSize=11.sp); Text("$freshCount",fontSize=20.sp,fontWeight=FontWeight.Bold) }
    Column(Modifier.weight(1f)) { Text("Cache",color=muted,fontSize=11.sp); Text("$cachedCount",fontSize=20.sp,fontWeight=FontWeight.Bold) }
    Column(Modifier.weight(1f)) { Text("Geen data",color=muted,fontSize=11.sp); Text("$unavailableCount",fontSize=20.sp,fontWeight=FontWeight.Bold) }
    if(loading && pendingCount>0) Column(Modifier.weight(1f)) { Text("In behandeling",color=muted,fontSize=11.sp); Text("$pendingCount",fontSize=20.sp,fontWeight=FontWeight.Bold) }
   }
   if(unavailableCount>0) Text("Een of meer modellen konden niet worden geladen. Bekijk de modelkaarten voor details.",color=muted,fontSize=11.sp)
   else if(cachedCount>0) Text("Cachedata wordt gebruikt voor modellen waarvan de live update mislukte.",color=muted,fontSize=11.sp)
   else if(loading) Text("Live gegevens worden bijgewerkt.",color=muted,fontSize=11.sp)
   else Text("Alle geselecteerde modellen hebben live data.",color=muted,fontSize=11.sp)
  }
  Glass { HourlyModelComparisonChart(activeModels, fahrenheit) }
  Glass { HourlyPrecipitationComparisonChart(activeModels) }
  Glass { HourlyWindComparisonChart(activeModels, windUnit) }
  ModelComparisonChart(activeModels, fahrenheit)
  activeModels.forEach { model ->
   val current=model.forecast?.current?.temperature?.let { if (fahrenheit) formatTemp(it, TemperatureUnit.Fahrenheit) else formatTemp(it, TemperatureUnit.Celsius) } ?: "—"
   val currentConditionCode=model.forecast?.current?.weatherCode
   val currentCondition=wmoText(currentConditionCode)
   val high=model.forecast?.daily?.maxTemperature?.firstOrNull()?.let { if (fahrenheit) formatTemp(it, TemperatureUnit.Fahrenheit) else formatTemp(it, TemperatureUnit.Celsius) } ?: "—"
   val low=model.forecast?.daily?.minTemperature?.firstOrNull()?.let { if (fahrenheit) formatTemp(it, TemperatureUnit.Fahrenheit) else formatTemp(it, TemperatureUnit.Celsius) } ?: "—"
   val rain=formatPrecipitationProbability(model.forecast?.daily?.precipitationProbabilityMax?.firstOrNull())
   val dailyPrecipitation=model.forecast?.daily?.precipitationSum?.firstOrNull()?.let { nl.misterverhoef.lekkerweertje.ui.weather.formatDailyPrecipitation(it, model.forecast.dailyUnits?.precipitationSum) } ?: "—"
   Glass {
    Text(model.title,fontSize=17.sp,fontWeight=FontWeight.SemiBold); Text(model.description,color=muted,fontSize=12.sp)
    Text(if(model.usingCache) "Opgeslagen · ${formatSavedAt(model.updatedAtMillis)} (${formatDataAge(model.updatedAtMillis)})" else if(model.forecast!=null) "Live · ${formatSavedAt(model.updatedAtMillis)} (${formatDataAge(model.updatedAtMillis)})" else if(model.error!=null) "Niet beschikbaar" else "Data ophalen…",color=muted,fontSize=10.sp)
    if(model.error!=null) Text(if(model.forecast != null && model.usingCache) "Live ophalen mislukt; opgeslagen waarden worden getoond." else "Niet beschikbaar: ${model.error}",color=muted,fontSize=11.sp)
    if(model.forecast!=null) {
     Row(Modifier.fillMaxWidth().padding(top=8.dp), verticalAlignment=Alignment.CenterVertically) {
      WeatherConditionIcon(currentConditionCode, size = 28.dp)
      Text(currentCondition, fontSize=14.sp, fontWeight=FontWeight.Medium, modifier=Modifier.padding(start=8.dp))
     }
     Row(Modifier.fillMaxWidth().padding(top=8.dp),horizontalArrangement=Arrangement.SpaceBetween) {
      Column { Text("Nu",color=muted,fontSize=11.sp); Text(current,fontSize=22.sp,fontWeight=FontWeight.Bold) }
      Column { Text("Max / min",color=muted,fontSize=11.sp); Text("${high} / ${low}",fontSize=18.sp,fontWeight=FontWeight.Medium) }
      Column { Text("Neerslag",color=muted,fontSize=11.sp); Text(rain,fontSize=18.sp,fontWeight=FontWeight.Medium) }
     }
     Row(Modifier.fillMaxWidth().padding(top=8.dp),horizontalArrangement=Arrangement.SpaceBetween) {
      Column {
       Text("Wind",color=muted,fontSize=11.sp)
       Text(formatModelWind(model.forecast.current?.windSpeed, model.forecast.current?.windDirection, windUnit) ?: "—",fontSize=16.sp,fontWeight=FontWeight.Medium)
      }
      Column {
       Text("Voelt als",color=muted,fontSize=11.sp)
       Text(model.forecast.current?.apparentTemperature?.let { if (fahrenheit) formatTemp(it, TemperatureUnit.Fahrenheit) else formatTemp(it, TemperatureUnit.Celsius) } ?: "—",fontSize=16.sp,fontWeight=FontWeight.Medium)
      }
      Column {
       Text("Neerslag vandaag",color=muted,fontSize=11.sp)
       Text(dailyPrecipitation,fontSize=16.sp,fontWeight=FontWeight.Medium)
      }
     }
    }
   }
  }
  Glass { Text("Bron: Open-Meteo · modellen worden afzonderlijk opgevraagd. Modelnamen en beschikbaarheid kunnen wijzigen.",color=muted,fontSize=12.sp) }
 }
}
@Composable
private fun SettingsPage(
    temperatureUnit: TemperatureUnit,
    windUnit: WindUnit,
    onTemperatureChange: (TemperatureUnit) -> Unit,
    onWindChange: (WindUnit) -> Unit,
    knmiApiKey: String,
    keySaved: Boolean,
    keyStatus: String?,
    onKnmiApiKeyChange: (String) -> Unit,
    onSaveKnmiApiKey: () -> Unit,
    onDeleteKnmiApiKey: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Instellingen", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Glass {
            Text("Temperatuur", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = temperatureUnit == TemperatureUnit.Celsius, onClick = { onTemperatureChange(TemperatureUnit.Celsius) }, label = { Text("Celsius (°C)") })
                FilterChip(selected = temperatureUnit == TemperatureUnit.Fahrenheit, onClick = { onTemperatureChange(TemperatureUnit.Fahrenheit) }, label = { Text("Fahrenheit (°F)") })
            }
        }
        Glass {
            Text("Windsnelheid", fontWeight = FontWeight.SemiBold)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                WindUnit.entries.forEach { unit ->
                    Row(
                        Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                            .selectable(selected = windUnit == unit, role = Role.RadioButton, onClick = { onWindChange(unit) })
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = windUnit == unit, onClick = null)
                        Text(when(unit) { WindUnit.Beaufort -> "Beaufort (Bft)"; WindUnit.Kmh -> "Kilometer per uur (km/u)"; WindUnit.Ms -> "Meter per seconde (m/s)"; WindUnit.Mph -> "Mijl per uur (mph)" }, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
        Glass {
            Text("KNMI radar API-key", fontWeight = FontWeight.SemiBold)
            Text("Voer een KNMI Data Platform-key in die toegang heeft tot de WMS-radarservice. De key wordt versleuteld op dit apparaat opgeslagen en niet naar onze servers gestuurd.", color = muted, fontSize = 12.sp)
            OutlinedTextField(
                value = knmiApiKey,
                onValueChange = onKnmiApiKeyChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("API-key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedBorderColor = tint, unfocusedBorderColor = edge,
                    focusedLabelColor = tint, unfocusedLabelColor = muted
                )
            )
            Text(if (keySaved) "Key opgeslagen (verborgen)" else "Geen persoonlijke key opgeslagen", color = muted, fontSize = 11.sp)
            keyStatus?.let { Text(it, color = if (it.startsWith("KNMI-key geldig")) Color(0xFF9BE7B0) else muted, fontSize = 12.sp) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSaveKnmiApiKey, enabled = knmiApiKey.isNotBlank()) { Text("Controleren & opslaan") }
                TextButton(onClick = onDeleteKnmiApiKey) { Text("Verwijderen") }
            }
        }
        Glass {
            Text("Over Lekker Weertje", fontWeight = FontWeight.SemiBold)
            Text("Weergegevens en plaatszoekopdrachten via Open-Meteo. Zoektermen worden naar de geocoder gestuurd; favoriete plaatsen worden lokaal opgeslagen. Je apparaatlocatie wordt alleen op verzoek gebruikt. Radar en waarschuwingen gebruiken externe openbare bronnen.", color = muted, fontSize = 13.sp)
        }
    }
}
@Composable private fun SimplePage(title: String, body: String) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Glass { Text(body, color = muted) }
    }
}
@Composable
private fun WeatherConditionIcon(code: Int?, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    if (code == 45 || code == 48) MistConditionIcon(modifier = modifier, size = size)
    else Text(wmoEmoji(code), fontSize = size.value.sp, modifier = modifier)
}

@Composable
private fun MistConditionIcon(modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 34.dp) {
    val glyphSize = size
    // Purpose-built, high-contrast mist glyph; emoji rendering varies by OEM and can
    // become nearly white-on-white on translucent glass cards.
    androidx.compose.foundation.Canvas(modifier.size(glyphSize)) {
        val stroke = this.size.height * 0.095f
        val color = Color(0xFFD8F3FF)
        val rows = listOf(0.30f, 0.52f, 0.74f)
        rows.forEachIndexed { index, y ->
            val start = this.size.width * (if (index == 1) 0.08f else 0.02f)
            val end = this.size.width * (if (index == 1) 0.92f else 0.82f)
            val mid = (start + end) / 2f
            val yy = this.size.height * y
            drawLine(color, androidx.compose.ui.geometry.Offset(start, yy), androidx.compose.ui.geometry.Offset(mid - this.size.width * 0.08f, yy), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, androidx.compose.ui.geometry.Offset(mid - this.size.width * 0.08f, yy), androidx.compose.ui.geometry.Offset(mid + this.size.width * 0.08f, yy + (if (index % 2 == 0) -stroke else stroke)), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
            drawLine(color, androidx.compose.ui.geometry.Offset(mid + this.size.width * 0.08f, yy + (if (index % 2 == 0) -stroke else stroke)), androidx.compose.ui.geometry.Offset(end, yy), strokeWidth = stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}

@Composable private fun WeatherHero(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF126A9A).copy(alpha = .42f), Color(0xFF082B4A).copy(alpha = .72f), Color(0xFF031B31).copy(alpha = .88f))
                )
            )
            .border(1.dp, tint.copy(alpha = .34f), RoundedCornerShape(28.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        content = content
    )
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


private fun formatSavedAt(millis: Long?): String = millis?.let {
    java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())
        .format(java.time.format.DateTimeFormatter.ofPattern("d MMM · HH:mm", java.util.Locale.getDefault()))
} ?: "—"
