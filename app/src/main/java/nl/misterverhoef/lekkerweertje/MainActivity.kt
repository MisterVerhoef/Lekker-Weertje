package nl.misterverhoef.lekkerweertje

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LekkerWeertjeApp() }
    }
}

private val BlueTop = Color(0xFF0B4D7D)
private val BlueMid = Color(0xFF07385F)
private val BlueBottom = Color(0xFF041D35)
private val Accent = Color(0xFF65CCFF)
private val Muted = Color(0xFFD1E8F8)
private val GlassBorder = Color.White.copy(alpha = .20f)

private enum class AppTab(val label: String, val icon: ImageVector) {
    Weather("Weer", Icons.Default.Home),
    Models("Modellen", Icons.Default.BarChart),
    Radar("Radar", Icons.Default.Radar),
    Alerts("Alerts", Icons.Default.Warning),
    More("Meer", Icons.Default.MoreHoriz)
}

@Composable
private fun LekkerWeertjeApp() {
    var tab by remember { mutableStateOf(AppTab.Weather) }
    var city by remember { mutableStateOf("Utrecht, NL") }
    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = BlueBottom, surface = BlueMid)) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(BlueTop, BlueMid, BlueBottom)))) {
            Scaffold(containerColor = Color.Transparent, bottomBar = { GlassNavigation(tab, onTab = { tab = it }) }) { insets ->
                Column(Modifier.fillMaxSize().padding(insets).statusBarsPadding()) {
                    Header(city, onCity = { city = if (city.startsWith("Utrecht")) "Brussel, BE" else "Utrecht, NL" })
                    when (tab) {
                        AppTab.Weather -> HomeScreen(city)
                        AppTab.Models -> ModelsScreen(city)
                        AppTab.Radar -> PlaceholderScreen("Radar", "Neerslagradar en tijdlijn")
                        AppTab.Alerts -> PlaceholderScreen("Waarschuwingen", "Officiële waarschuwingen per land en locatie")
                        AppTab.More -> MoreScreen()
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(city: String, onCity: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🌤️", fontSize = 25.sp)
            Spacer(Modifier.width(8.dp))
            Text("Lekker Weertje?", fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.weight(1f))
            RoundIcon(Icons.Default.Search, "Zoeken")
            Spacer(Modifier.width(7.dp))
            RoundIcon(Icons.Default.Notifications, "Meldingen")
        }
        Spacer(Modifier.height(12.dp))
        Surface(onClick = onCity, shape = CircleShape, color = Color.White.copy(alpha = .12f), border = BorderStroke(1.dp, GlassBorder)) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, null, tint = Accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(city, fontSize = 14.sp)
                Text("  ▾", color = Muted)
            }
        }
    }
}

@Composable
private fun HomeScreen(city: String) {
    val isBrussels = city.startsWith("Brussel")
    val temp = if (isBrussels) 12 else 14
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("$temp°", fontSize = 82.sp, fontWeight = FontWeight.Light, lineHeight = 86.sp)
                Text("Voelt als ${temp - 1}°", color = Muted, fontSize = 17.sp)
                Text(if (isBrussels) "Regenachtig" else "Licht bewolkt", fontSize = 20.sp, fontWeight = FontWeight.Medium)
                Text("H: ${temp + 1}°   L: ${temp - 5}°", color = Muted, fontSize = 14.sp)
            }
            Text(if (isBrussels) "🌧️" else "🌤️", fontSize = 78.sp)
        }
        GlassCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Metric(Icons.Default.Air, "Wind", "18 km/u", "ZW")
                ThinDivider()
                Metric(Icons.Default.WaterDrop, "Regen", "20%", "0,2 mm")
                ThinDivider()
                Metric(Icons.Default.WbSunny, "UV", "3", "Matig")
            }
        }
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.CloudQueue, null, tint = Accent, modifier = Modifier.size(25.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Luchtkwaliteit", fontWeight = FontWeight.SemiBold)
                    Text("AQI 28 · Goed (demo)", color = Muted, fontSize = 12.sp)
                }
                Text("GOED", color = Color(0xFF7BE8A0), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
        GlassCard {
            Text("Komende uren", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val times = listOf("Nu", "13:00", "14:00", "15:00", "16:00", "17:00", "18:00")
                val icons = listOf("🌦️", "🌧️", "🌧️", "☁️", "🌤️", "🌤️", "☀️")
                val rain = listOf(20, 60, 70, 40, 20, 10, 5)
                times.forEachIndexed { i, time ->
                    Column(Modifier.width(66.dp).clip(RoundedCornerShape(16.dp)).background(if (i == 0) Accent.copy(alpha = .20f) else Color.White.copy(alpha = .06f)).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(time, fontSize = 11.sp, color = Muted)
                        Text(icons[i], fontSize = 24.sp, modifier = Modifier.padding(vertical = 7.dp))
                        Text("${temp + (i / 3)}°", fontWeight = FontWeight.Bold)
                        Text("💧${rain[i]}%", fontSize = 10.sp, color = Muted)
                    }
                }
            }
        }
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Cloud, null, tint = Accent)
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text("Vandaag", fontWeight = FontWeight.Bold)
                    Text("Later kans op een bui, daarna droger.", color = Muted, fontSize = 12.sp)
                }
                Text("${temp + 1}° / ${temp - 5}°", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ModelsScreen(city: String) {
    var selectedDay by remember { mutableIntStateOf(0) }
    val dates = listOf("Morgen", "Overmorgen", "Vrijdag")
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Weermodellen", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("Modelvergelijking · $city", color = Muted, fontSize = 13.sp)
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selectedDay = (selectedDay - 1).coerceAtLeast(0) }) { Text("‹", fontSize = 22.sp) }
                Text("${dates[selectedDay]} · 12:00", modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { selectedDay = (selectedDay + 1).coerceAtMost(2) }) { Text("›", fontSize = 22.sp) }
            }
            HorizontalDivider(color = GlassBorder)
            Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("MODEL", color = Muted, fontSize = 10.sp)
                Text("TEMP", color = Muted, fontSize = 10.sp)
                Text("REGEN", color = Muted, fontSize = 10.sp)
                Text("WIND", color = Muted, fontSize = 10.sp)
            }
            ModelLine("ECMWF", "14°", "0,8 mm", "18 km/u")
            ModelLine("ICON", "13°", "2,1 mm", "21 km/u")
            ModelLine("KNMI", "15°", "0,0 mm", "17 km/u")
            ModelLine("GFS", "14°", "1,5 mm", "20 km/u")
        }
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Layers, null, tint = Accent, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Modelindicatie", fontWeight = FontWeight.Bold)
                    Text("14° · gemiddelde demo-data", color = Muted, fontSize = 12.sp)
                }
            }
            Text("Deze cijfers zijn placeholders en geen actuele modelruns.", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ModelLine(model: String, temperature: String, rain: String, wind: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(model, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(temperature, modifier = Modifier.weight(.65f), fontWeight = FontWeight.Bold)
        Text(rain, modifier = Modifier.weight(1f), fontSize = 12.sp)
        Text(wind, modifier = Modifier.weight(1f), fontSize = 12.sp)
    }
    HorizontalDivider(color = Color.White.copy(alpha = .08f))
}

@Composable
private fun PlaceholderScreen(title: String, description: String) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        GlassCard {
            Text(description, fontSize = 16.sp)
            Text("Deze functie volgt in een volgende ontwikkelstap.", color = Muted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun MoreScreen() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Meer", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        listOf("Locaties", "Weerhistorie", "Kaarten", "Instellingen", "Databronnen", "Over de app").forEach { item ->
            GlassCard { Text(item, fontWeight = FontWeight.SemiBold); Text("Beheer en informatie", color = Muted, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun RowScope.Metric(icon: ImageVector, title: String, value: String, detail: String) {
    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = Accent, modifier = Modifier.size(21.dp))
        Text(title, color = Muted, fontSize = 11.sp)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(detail, color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun ThinDivider() {
    Box(Modifier.width(1.dp).height(45.dp).background(GlassBorder))
}

@Composable
private fun GlassCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .15f), Color.White.copy(alpha = .075f)))).padding(15.dp), content = content)
}

@Composable
private fun RoundIcon(icon: ImageVector, description: String) {
    Surface(onClick = {}, shape = CircleShape, color = Color.White.copy(alpha = .12f), border = BorderStroke(1.dp, GlassBorder), modifier = Modifier.size(40.dp)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, description, modifier = Modifier.size(20.dp)) }
    }
}

@Composable
private fun GlassNavigation(current: AppTab, onTab: (AppTab) -> Unit) {
    Surface(shape = RoundedCornerShape(25.dp), color = Color.White.copy(alpha = .10f), border = BorderStroke(1.dp, GlassBorder), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 5.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            AppTab.entries.forEach { item ->
                val active = item == current
                Column(Modifier.clip(RoundedCornerShape(16.dp)).background(if (active) Accent.copy(alpha = .22f) else Color.Transparent).clickable { onTab(item) }.padding(horizontal = 8.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(item.icon, null, tint = if (active) Accent else Color.White.copy(alpha = .85f), modifier = Modifier.size(20.dp))
                    Text(item.label, fontSize = 10.sp)
                }
            }
        }
    }
}
