package nl.misterverhoef.lekkerweertje.feature.alerts

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nl.misterverhoef.lekkerweertje.core.domain.AlertPreferences
import nl.misterverhoef.lekkerweertje.core.domain.AlertSchedulePolicy
import nl.misterverhoef.lekkerweertje.core.domain.AlertSeverity
import nl.misterverhoef.lekkerweertje.core.domain.LocalAlertType
import nl.misterverhoef.lekkerweertje.core.domain.LocalWeatherAlert
import nl.misterverhoef.lekkerweertje.core.domain.RainSensitivity
import nl.misterverhoef.lekkerweertje.core.domain.WeatherAlert
import nl.misterverhoef.lekkerweertje.core.domain.WeatherFormatters
import nl.misterverhoef.lekkerweertje.core.network.MeteoAlarmClient
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassCard
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassErrorCard
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassShimmerCard
import nl.misterverhoef.lekkerweertje.core.ui.components.GlassStatusBanner
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertOrange
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertRed
import nl.misterverhoef.lekkerweertje.core.ui.theme.AlertYellow
import nl.misterverhoef.lekkerweertje.core.ui.theme.LocalGlassPalette
import nl.misterverhoef.lekkerweertje.core.ui.theme.StatusGreen

@Composable
fun AlertsScreen(
    uiState: AlertsUiState,
    onSelectCountry: (String) -> Unit,
    onRefresh: () -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    onNotificationPermissionResult: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
    onRainAlertToggle: (Boolean) -> Unit,
    onRainSensitivityChange: (RainSensitivity) -> Unit,
    onThunderstormToggle: (Boolean) -> Unit,
    onWindToggle: (Boolean) -> Unit,
    onWindThresholdChange: (Int) -> Unit,
    onFrostSnowToggle: (Boolean) -> Unit,
    onHeatUvToggle: (Boolean) -> Unit,
    onAirQualityToggle: (Boolean) -> Unit,
    onOfficialPushToggle: (Boolean) -> Unit,
    onQuietHoursToggle: (Boolean) -> Unit = {},
    onQuietHoursWindowChange: (Int, Int) -> Unit = { _, _ -> },
    onQuietHoursAllowRedToggle: (Boolean) -> Unit = {},
    onMorningBriefingToggle: (Boolean) -> Unit = {},
    onMorningBriefingTimeChange: (Int, Int) -> Unit = { _, _ -> },
    onSendTestMorningBriefing: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val glass = LocalGlassPalette.current
    val snapshot = uiState.snapshot

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onNotificationPermissionResult(granted)
    }

    val countryChips = remember(uiState.activeLocationCountryCode) {
        (listOf(uiState.activeLocationCountryCode) + MeteoAlarmClient.QUICK_FILTER_CODES)
            .distinct()
            .map { code ->
                MeteoAlarmClient.SUPPORTED_COUNTRIES.firstOrNull { it.isoCode == code }
                    ?: nl.misterverhoef.lekkerweertje.core.network.SupportedAlertCountry(
                        isoCode = code,
                        feedSlug = "",
                        nameNl = code,
                        agencyName = "MeteoAlarm"
                    )
            }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("alerts_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Alerts & Waarschuwingen",
                        style = MaterialTheme.typography.headlineMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = "Regen- & weeralerts voor ${uiState.activeLocationName} · MeteoAlarm",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("alerts_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Alerts verversen",
                        tint = glass.accent
                    )
                }
            }
        }

        // Section 1: Location-specific rain & weather alerts
        item(key = "local_section_title") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Voor jouw locatie · ${uiState.activeLocationName}",
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary
                )
                if (uiState.localAlerts.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(AlertOrange.copy(alpha = 0.22f))
                            .border(1.dp, AlertOrange.copy(alpha = 0.65f), CircleShape)
                            .padding(horizontal = 9.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${uiState.localAlerts.size} actief",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = AlertOrange
                        )
                    }
                }
            }
        }

        if (uiState.localAlerts.isEmpty()) {
            item(key = "local_all_clear") {
                GlassCard(
                    borderColor = StatusGreen.copy(alpha = 0.45f),
                    modifier = Modifier.testTag("local_alerts_clear_card")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = StatusGreen,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Geen actieve regen- of weeralerts",
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Voor ${uiState.activeLocationName} wordt op dit moment geen regen, onweer, zware windstoot, vorst, sterke UV of slechte luchtkwaliteit boven jouw drempels verwacht.",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }
            }
        } else {
            items(uiState.localAlerts, key = { it.id }) { localAlert ->
                LocalAlertDetailCard(alert = localAlert)
            }
        }

        // Section 2: Location alert controls & Android push notifications
        item(key = "alert_controls") {
            LocationAlertControlsCard(
                locationName = uiState.activeLocationName,
                alertPrefs = uiState.alertPreferences,
                hasPermission = uiState.hasNotificationPermission,
                feedback = uiState.notificationFeedback,
                onRequestNotificationsToggle = { wantEnabled ->
                    if (wantEnabled &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !uiState.hasNotificationPermission
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onNotificationsToggle(wantEnabled)
                    }
                },
                onSendTestNotification = onSendTestNotification,
                onRainAlertToggle = onRainAlertToggle,
                onRainSensitivityChange = onRainSensitivityChange,
                onThunderstormToggle = onThunderstormToggle,
                onWindToggle = onWindToggle,
                onWindThresholdChange = onWindThresholdChange,
                onFrostSnowToggle = onFrostSnowToggle,
                onHeatUvToggle = onHeatUvToggle,
                onAirQualityToggle = onAirQualityToggle,
                onOfficialPushToggle = onOfficialPushToggle
            )
        }

        // Section 2b: Night Quiet Hours & Daily Morning Weather Briefing
        item(key = "quiet_hours_and_briefing") {
            QuietHoursAndBriefingCard(
                locationName = uiState.activeLocationName,
                alertPrefs = uiState.alertPreferences,
                hasPermission = uiState.hasNotificationPermission,
                onQuietHoursToggle = onQuietHoursToggle,
                onQuietHoursWindowChange = onQuietHoursWindowChange,
                onQuietHoursAllowRedToggle = onQuietHoursAllowRedToggle,
                onMorningBriefingToggle = onMorningBriefingToggle,
                onMorningBriefingTimeChange = onMorningBriefingTimeChange,
                onSendTestMorningBriefing = onSendTestMorningBriefing
            )
        }

        // Section 3: Official European country warnings (MeteoAlarm / KNMI)
        item(key = "official_section_title") {
            Column(Modifier.padding(top = 4.dp)) {
                Text(
                    text = if (uiState.isFilteredToActiveLocation) {
                        "Officiële waarschuwingen · ${uiState.activeLocationName}"
                    } else {
                        "Officiële landwaarschuwingen"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary
                )
                Text(
                    text = if (uiState.isFilteredToActiveLocation) {
                        "Alleen meldingen voor ${uiState.activeLocationScopeLabel} · ${snapshot?.sourceName ?: "MeteoAlarm / KNMI"}"
                    } else {
                        snapshot?.sourceName ?: "MeteoAlarm CAP-feeds (Europa incl. KNMI)"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        }

        // Country quick-filter chips
        item(key = "country_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                countryChips.forEach { country ->
                    val selected = country.isoCode == uiState.selectedCountryCode
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .clip(CircleShape)
                            .background(if (selected) glass.activeChipBackground else glass.surfaceBottom)
                            .border(
                                1.dp,
                                if (selected) glass.borderHighlight else glass.border,
                                CircleShape
                            )
                            .clickable { onSelectCountry(country.isoCode) }
                            .testTag("alert_country_${country.isoCode}")
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${country.isoCode} · ${country.nameNl}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) glass.textPrimary else glass.textSecondary
                        )
                    }
                }
            }
        }

        if (uiState.isOffline && snapshot != null) {
            item(key = "offline") {
                GlassStatusBanner(
                    message = "Offline · opgeslagen waarschuwingen (${WeatherFormatters.formatRelativeAgeNl(snapshot.fetchedAtEpochMs)})",
                    actionLabel = "Ververs",
                    onAction = onRefresh
                )
            }
        }

        if (snapshot == null) {
            if (uiState.errorMessage != null && !uiState.isLoading) {
                item(key = "error") {
                    GlassErrorCard(
                        title = "Waarschuwingen niet geladen",
                        message = uiState.errorMessage,
                        onRetry = onRefresh
                    )
                }
            } else {
                item(key = "shimmer_1") { GlassShimmerCard(height = 110.dp) }
            }
        } else if (snapshot.alerts.isEmpty()) {
            item(key = "code_green") {
                GlassCard(borderColor = StatusGreen.copy(alpha = 0.45f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = StatusGreen,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            val scopeTitle = if (uiState.isFilteredToActiveLocation) {
                                uiState.activeLocationScopeLabel
                            } else {
                                snapshot.countryNameNl
                            }
                            Text(
                                text = "Code Groen · $scopeTitle",
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Er zijn momenteel geen actieve officiële waarschuwingen (Code Geel, Oranje of Rood) voor $scopeTitle.",
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }
            }
        } else {
            items(snapshot.alerts, key = { it.id }) { alert ->
                AlertDetailCard(alert = alert)
            }
        }

        if (snapshot != null) {
            item(key = "footer") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = glass.textSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = WeatherFormatters.formatRelativeAgeNl(snapshot.fetchedAtEpochMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textSecondary
                        )
                    }
                    Text(
                        text = "Bron: ${snapshot.sourceName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun LocalAlertDetailCard(alert: LocalWeatherAlert) {
    val glass = LocalGlassPalette.current
    var expanded by remember { mutableStateOf(false) }

    val accentColor = when {
        alert.severity == AlertSeverity.RED -> AlertRed
        alert.severity == AlertSeverity.ORANGE -> AlertOrange
        alert.type == LocalAlertType.RAIN -> glass.accent
        else -> AlertYellow
    }

    val icon: ImageVector = when (alert.type) {
        LocalAlertType.RAIN -> Icons.Outlined.WaterDrop
        LocalAlertType.THUNDERSTORM -> Icons.Outlined.Thunderstorm
        LocalAlertType.WIND -> Icons.Outlined.Air
        LocalAlertType.FROST_SNOW -> Icons.Outlined.AcUnit
        LocalAlertType.HEAT_UV -> Icons.Outlined.WbSunny
        LocalAlertType.AIR_QUALITY -> Icons.Outlined.CloudQueue
    }

    GlassCard(
        borderColor = accentColor.copy(alpha = 0.65f),
        onClick = { expanded = !expanded },
        modifier = Modifier.testTag("local_alert_card_${alert.type.name}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = alert.type.labelNl,
                tint = accentColor,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.20f))
                            .border(1.dp, accentColor.copy(alpha = 0.70f), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = alert.type.labelNl.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accentColor
                        )
                    }
                    Text(
                        text = alert.timingLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = alert.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary
                )
                Text(
                    text = alert.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Inklappen" else "Uitklappen",
                tint = glass.textSecondary
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(top = 10.dp)) {
                HorizontalDivider(color = glass.borderSubtle)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = alert.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textPrimary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocationAlertControlsCard(
    locationName: String,
    alertPrefs: AlertPreferences,
    hasPermission: Boolean,
    feedback: String?,
    onRequestNotificationsToggle: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
    onRainAlertToggle: (Boolean) -> Unit,
    onRainSensitivityChange: (RainSensitivity) -> Unit,
    onThunderstormToggle: (Boolean) -> Unit,
    onWindToggle: (Boolean) -> Unit,
    onWindThresholdChange: (Int) -> Unit,
    onFrostSnowToggle: (Boolean) -> Unit,
    onHeatUvToggle: (Boolean) -> Unit,
    onAirQualityToggle: (Boolean) -> Unit,
    onOfficialPushToggle: (Boolean) -> Unit
) {
    val glass = LocalGlassPalette.current
    var showRules by remember { mutableStateOf(false) }

    val enabledCount = listOf(
        alertPrefs.rainEnabled,
        alertPrefs.thunderstormEnabled,
        alertPrefs.windEnabled,
        alertPrefs.frostSnowEnabled,
        alertPrefs.heatUvEnabled,
        alertPrefs.airQualityEnabled
    ).count { it }

    GlassCard(modifier = Modifier.testTag("location_alert_controls_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = glass.accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Meldingen voor $locationName",
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary
                )
                Text(
                    text = if (alertPrefs.notificationsEnabled && hasPermission) {
                        "Actief · controleert op de achtergrond op regen en alerts"
                    } else {
                        "Ontvang een Android-melding bij naderende regen of weeralerts"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = alertPrefs.notificationsEnabled && hasPermission,
                onCheckedChange = onRequestNotificationsToggle,
                modifier = Modifier.testTag("alerts_notifications_switch")
            )
        }

        if (feedback != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = feedback,
                style = MaterialTheme.typography.labelSmall,
                color = glass.accent
            )
        }

        if (alertPrefs.notificationsEnabled && hasPermission) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onSendTestNotification,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = glass.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp)
                    .testTag("alerts_send_test_notification")
            ) {
                Text("Stuur testmelding voor $locationName")
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = glass.borderSubtle)
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 44.dp)
                .clickable { showRules = !showRules }
                .testTag("alerts_toggle_rules_panel"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = null,
                tint = glass.accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Alert-types & drempels instellen",
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.textPrimary
                )
                Text(
                    text = "$enabledCount van 6 lokale alert-types actief",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary
                )
            }
            Icon(
                imageVector = if (showRules) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (showRules) "Verberg instellingen" else "Toon instellingen",
                tint = glass.textSecondary
            )
        }

        AnimatedVisibility(visible = showRules) {
            Column(
                modifier = Modifier.padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(color = glass.borderSubtle)

                AlertToggleRow(
                    title = "Regenalarm (15-min & uur)",
                    subtitle = "Waarschuwt bij naderende of actieve regen in $locationName",
                    checked = alertPrefs.rainEnabled,
                    tag = "alert_toggle_rain",
                    onCheckedChange = onRainAlertToggle
                )
                if (alertPrefs.rainEnabled) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RainSensitivity.entries.forEach { sensitivity ->
                            SmallAlertChip(
                                label = sensitivity.labelNl,
                                selected = alertPrefs.rainSensitivity == sensitivity,
                                tag = "rain_sensitivity_${sensitivity.name}",
                                onClick = { onRainSensitivityChange(sensitivity) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = glass.borderSubtle)
                AlertToggleRow(
                    title = "Onweer & hagel",
                    subtitle = "Directe melding bij onweersbuien in de komende 12 uur",
                    checked = alertPrefs.thunderstormEnabled,
                    tag = "alert_toggle_storm",
                    onCheckedChange = onThunderstormToggle
                )

                HorizontalDivider(color = glass.borderSubtle)
                AlertToggleRow(
                    title = "Harde wind & windstoten",
                    subtitle = "Meldt stevige windstoten boven jouw gekozen drempel",
                    checked = alertPrefs.windEnabled,
                    tag = "alert_toggle_wind",
                    onCheckedChange = onWindToggle
                )
                if (alertPrefs.windEnabled) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(45, 55, 70).forEach { kmh ->
                            SmallAlertChip(
                                label = "≥ $kmh km/u",
                                selected = alertPrefs.windGustThresholdKmh == kmh,
                                tag = "wind_threshold_$kmh",
                                onClick = { onWindThresholdChange(kmh) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = glass.borderSubtle)
                AlertToggleRow(
                    title = "Vorst, sneeuw & gladheid",
                    subtitle = "Bij temperaturen ≤ 0°C, sneeuwval of ijzel",
                    checked = alertPrefs.frostSnowEnabled,
                    tag = "alert_toggle_frost",
                    onCheckedChange = onFrostSnowToggle
                )

                HorizontalDivider(color = glass.borderSubtle)
                AlertToggleRow(
                    title = "Sterke UV & hitte",
                    subtitle = "Bij UV-index ≥ 6 of temperaturen vanaf 28°C",
                    checked = alertPrefs.heatUvEnabled,
                    tag = "alert_toggle_heat_uv",
                    onCheckedChange = onHeatUvToggle
                )

                HorizontalDivider(color = glass.borderSubtle)
                AlertToggleRow(
                    title = "Luchtkwaliteit (CAMS Europa)",
                    subtitle = "Waarschuwt bij verhoogde luchtvervuiling (AQI ≥ 61)",
                    checked = alertPrefs.airQualityEnabled,
                    tag = "alert_toggle_aqi",
                    onCheckedChange = onAirQualityToggle
                )

                HorizontalDivider(color = glass.borderSubtle)
                AlertToggleRow(
                    title = "Officiële KNMI / MeteoAlarm push",
                    subtitle = "Stuur ook een melding bij Code Geel, Oranje of Rood",
                    checked = alertPrefs.officialWarningsPushEnabled,
                    tag = "alert_toggle_official_push",
                    onCheckedChange = onOfficialPushToggle
                )
            }
        }
    }
}

@Composable
private fun AlertToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val glass = LocalGlassPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = glass.textSecondary)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuietHoursAndBriefingCard(
    locationName: String,
    alertPrefs: AlertPreferences,
    hasPermission: Boolean,
    onQuietHoursToggle: (Boolean) -> Unit,
    onQuietHoursWindowChange: (Int, Int) -> Unit,
    onQuietHoursAllowRedToggle: (Boolean) -> Unit,
    onMorningBriefingToggle: (Boolean) -> Unit,
    onMorningBriefingTimeChange: (Int, Int) -> Unit,
    onSendTestMorningBriefing: () -> Unit
) {
    val glass = LocalGlassPalette.current
    val quietPresets = remember {
        listOf(
            22 to 7,
            23 to 7,
            21 to 8,
            23 to 8
        )
    }
    val briefingTimes = remember {
        listOf(
            6 to 30,
            7 to 0,
            7 to 30,
            8 to 0
        )
    }

    GlassCard(modifier = Modifier.testTag("quiet_hours_briefing_card")) {
        // Part 1: Quiet Hours at night
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Bedtime,
                contentDescription = null,
                tint = glass.accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Stille uren 's nachts",
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary
                )
                Text(
                    text = if (alertPrefs.quietHoursEnabled) {
                        "Gedempt van ${AlertSchedulePolicy.formatQuietWindowLabel(alertPrefs.quietStartHour, alertPrefs.quietEndHour)}"
                    } else {
                        "Ook 's nachts meldingen ontvangen bij weeralerts"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = alertPrefs.quietHoursEnabled,
                onCheckedChange = onQuietHoursToggle,
                modifier = Modifier.testTag("alerts_quiet_hours_switch")
            )
        }

        AnimatedVisibility(visible = alertPrefs.quietHoursEnabled) {
            Column(
                modifier = Modifier.padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quietPresets.forEach { (start, end) ->
                        val selected = alertPrefs.quietStartHour == start && alertPrefs.quietEndHour == end
                        SmallAlertChip(
                            label = AlertSchedulePolicy.formatQuietWindowLabel(start, end),
                            selected = selected,
                            tag = "quiet_window_${start}_${end}",
                            onClick = { onQuietHoursWindowChange(start, end) }
                        )
                    }
                }
                AlertToggleRow(
                    title = "Code Rood altijd doorlaten",
                    subtitle = "Noodwaarschuwingen (Code Rood) mogen stille uren doorbreken",
                    checked = alertPrefs.quietHoursAllowRed,
                    tag = "alerts_quiet_allow_red_switch",
                    onCheckedChange = onQuietHoursAllowRedToggle
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = glass.borderSubtle)
        Spacer(Modifier.height(12.dp))

        // Part 2: Daily Morning Weather Briefing
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.WbTwilight,
                contentDescription = null,
                tint = AlertYellow,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Dagelijkse ochtend-weerbriefing",
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary
                )
                Text(
                    text = if (alertPrefs.morningBriefingEnabled) {
                        "Rond ${AlertSchedulePolicy.formatBriefingTimeLabel(alertPrefs.morningBriefingHour, alertPrefs.morningBriefingMinute)} · weerpraatje & kledingadvies"
                    } else {
                        "Kort Nederlands dagoverzicht met temperatuur, neerslag en kledingtip"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = alertPrefs.morningBriefingEnabled,
                onCheckedChange = onMorningBriefingToggle,
                modifier = Modifier.testTag("alerts_morning_briefing_switch")
            )
        }

        AnimatedVisibility(visible = alertPrefs.morningBriefingEnabled) {
            Column(
                modifier = Modifier.padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    briefingTimes.forEach { (hour, minute) ->
                        val selected = alertPrefs.morningBriefingHour == hour && alertPrefs.morningBriefingMinute == minute
                        SmallAlertChip(
                            label = AlertSchedulePolicy.formatBriefingTimeLabel(hour, minute),
                            selected = selected,
                            tag = "briefing_time_${hour}_${minute}",
                            onClick = { onMorningBriefingTimeChange(hour, minute) }
                        )
                    }
                }
                if (alertPrefs.notificationsEnabled && hasPermission) {
                    OutlinedButton(
                        onClick = onSendTestMorningBriefing,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AlertYellow),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("alerts_send_test_briefing")
                    ) {
                        Text("Stuur voorbeeld-ochtendbriefing ($locationName)")
                    }
                } else {
                    Text(
                        text = "Schakel hierboven achtergrondmeldingen in om de ochtendbriefing automatisch te ontvangen.",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallAlertChip(
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val glass = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(CircleShape)
            .background(if (selected) glass.activeChipBackground else glass.surfaceBottom)
            .border(1.dp, if (selected) glass.borderHighlight else glass.border, CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) glass.textPrimary else glass.textSecondary
        )
    }
}

@Composable
private fun AlertDetailCard(alert: WeatherAlert) {
    val glass = LocalGlassPalette.current
    val uriHandler = LocalUriHandler.current
    var expanded by remember { mutableStateOf(alert.severity.priority >= AlertSeverity.ORANGE.priority) }

    val severityColor: Color = when (alert.severity) {
        AlertSeverity.RED -> AlertRed
        AlertSeverity.ORANGE -> AlertOrange
        AlertSeverity.YELLOW -> AlertYellow
        AlertSeverity.GREEN -> StatusGreen
    }

    GlassCard(
        borderColor = severityColor.copy(alpha = 0.60f),
        onClick = { expanded = !expanded },
        modifier = Modifier.testTag("alert_card_${alert.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = severityColor,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(severityColor.copy(alpha = 0.22f))
                            .border(1.dp, severityColor, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = alert.severity.codeLabelNl.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = severityColor
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = alert.eventType,
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.textPrimary
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = alert.areaDesc,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary
                )
                Text(
                    text = WeatherFormatters.formatAlertTimeWindowNl(alert.effectiveIso, alert.expiresIso),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Inklappen" else "Uitklappen",
                tint = glass.textSecondary
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(Modifier.padding(top = 12.dp)) {
                HorizontalDivider(color = glass.borderSubtle)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = alert.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textPrimary
                )
                if (alert.instruction.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Advies: ${alert.instruction}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = severityColor
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Instantie: ${alert.senderName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                    if (alert.webUrl.startsWith("http")) {
                        TextButton(
                            onClick = { uriHandler.openUri(alert.webUrl) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Originele melding", style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}
