package nl.misterverhoef.lekkerweertje.core.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import nl.misterverhoef.lekkerweertje.MainActivity
import nl.misterverhoef.lekkerweertje.R
import nl.misterverhoef.lekkerweertje.core.domain.LocalAlertType
import nl.misterverhoef.lekkerweertje.core.domain.LocalWeatherAlert
import nl.misterverhoef.lekkerweertje.core.domain.UserPreferences
import nl.misterverhoef.lekkerweertje.core.domain.WeatherAlert
import nl.misterverhoef.lekkerweertje.core.domain.WeatherBriefingEngine
import nl.misterverhoef.lekkerweertje.core.domain.WeatherFormatters
import nl.misterverhoef.lekkerweertje.core.domain.WeatherSnapshot

object WeatherAlertNotifier {
    const val CHANNEL_RAIN = "lekker_weertje_rain"
    const val CHANNEL_WEATHER = "lekker_weertje_weather"
    const val CHANNEL_BRIEFING = "lekker_weertje_briefing"

    private const val NOTIFICATION_ID_RAIN = 3001
    private const val NOTIFICATION_ID_WEATHER = 3002
    private const val NOTIFICATION_ID_OFFICIAL = 3003
    private const val NOTIFICATION_ID_BRIEFING = 3004
    private const val NOTIFICATION_ID_TEST = 3099

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val rainChannel = NotificationChannel(
            CHANNEL_RAIN,
            "Regenalarm",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Meldingen bij naderende of actieve neerslag op jouw locatie."
        }

        val weatherChannel = NotificationChannel(
            CHANNEL_WEATHER,
            "Weeralerts & Waarschuwingen",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Meldingen voor onweer, harde wind, vorst, UV, luchtkwaliteit en KNMI/MeteoAlarm."
        }

        val briefingChannel = NotificationChannel(
            CHANNEL_BRIEFING,
            "Ochtend-weerbriefing",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Dagelijks Nederlands weerpraatje en kledingadvies voor jouw actieve plaats."
        }

        manager.createNotificationChannel(rainChannel)
        manager.createNotificationChannel(weatherChannel)
        manager.createNotificationChannel(briefingChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun notifyLocalAlerts(context: Context, locationName: String, alerts: List<LocalWeatherAlert>) {
        if (alerts.isEmpty() || !hasNotificationPermission(context)) return
        ensureChannels(context)

        val rainAlert = alerts.firstOrNull { it.type == LocalAlertType.RAIN }
        if (rainAlert != null) {
            postNotification(
                context = context,
                channelId = CHANNEL_RAIN,
                notificationId = NOTIFICATION_ID_RAIN,
                title = rainAlert.title,
                body = rainAlert.summary,
                bigText = "${rainAlert.summary}\n${rainAlert.detail}"
            )
        }

        val otherAlerts = alerts.filter { it.type != LocalAlertType.RAIN }
        if (otherAlerts.isNotEmpty()) {
            val primary = otherAlerts.first()
            val title = if (otherAlerts.size == 1) {
                primary.title
            } else {
                "${otherAlerts.size} weeralerts voor $locationName"
            }
            val body = otherAlerts.joinToString(" · ") { it.type.labelNl }
            val bigText = otherAlerts.joinToString("\n") { "• ${it.title}: ${it.summary}" }
            postNotification(
                context = context,
                channelId = CHANNEL_WEATHER,
                notificationId = NOTIFICATION_ID_WEATHER,
                title = title,
                body = body,
                bigText = bigText
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun notifyOfficialAlert(context: Context, alert: WeatherAlert) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        postNotification(
            context = context,
            channelId = CHANNEL_WEATHER,
            notificationId = NOTIFICATION_ID_OFFICIAL,
            title = "${alert.severity.codeLabelNl}: ${alert.eventType} (${alert.areaDesc})",
            body = alert.description.ifBlank { alert.title },
            bigText = buildString {
                append(alert.description.ifBlank { alert.title })
                if (alert.instruction.isNotBlank()) {
                    append("\nAdvies: ")
                    append(alert.instruction)
                }
            }
        )
    }

    @SuppressLint("MissingPermission")
    fun sendTestNotification(
        context: Context,
        locationName: String,
        activeLocalAlerts: List<LocalWeatherAlert>
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val title = if (activeLocalAlerts.isNotEmpty()) {
            activeLocalAlerts.first().title
        } else {
            "Regen- & weeralerts actief voor $locationName"
        }
        val body = if (activeLocalAlerts.isNotEmpty()) {
            activeLocalAlerts.first().summary
        } else {
            "Je ontvangt automatisch een melding bij naderende regen, windstoten, onweer of vorst."
        }
        postNotification(
            context = context,
            channelId = CHANNEL_RAIN,
            notificationId = NOTIFICATION_ID_TEST,
            title = title,
            body = body,
            bigText = body
        )
        return true
    }

    @SuppressLint("MissingPermission")
    fun notifyMorningBriefing(
        context: Context,
        locationName: String,
        snapshot: WeatherSnapshot,
        userPrefs: UserPreferences
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val briefing = WeatherBriefingEngine.buildBriefing(snapshot, userPrefs)
        val today = snapshot.daily.firstOrNull()
        val tempPart = if (today != null) {
            val min = WeatherFormatters.formatTemperature(today.tempMinC, userPrefs.temperatureUnit)
            val max = WeatherFormatters.formatTemperature(today.tempMaxC, userPrefs.temperatureUnit, includeUnit = true)
            " ($min / $max)"
        } else {
            " (${WeatherFormatters.formatTemperature(snapshot.current.temperatureC, userPrefs.temperatureUnit, includeUnit = true)})"
        }

        val title = "Goedemorgen · $locationName$tempPart"
        val body = briefing.headline
        val clothingText = briefing.clothingItems.joinToString(", ") { it.label }
        val bigText = buildString {
            append(briefing.summary)
            if (clothingText.isNotBlank()) {
                append("\nKleding: ")
                append(clothingText)
            }
        }

        postNotification(
            context = context,
            channelId = CHANNEL_BRIEFING,
            notificationId = NOTIFICATION_ID_BRIEFING,
            title = title,
            body = body,
            bigText = bigText,
            priority = NotificationCompat.PRIORITY_DEFAULT
        )
        return true
    }

    @SuppressLint("MissingPermission")
    private fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        bigText: String,
        priority: Int = NotificationCompat.PRIORITY_HIGH
    ) {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_weather)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
}
