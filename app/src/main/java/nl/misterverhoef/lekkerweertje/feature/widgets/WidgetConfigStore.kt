package nl.misterverhoef.lekkerweertje.feature.widgets

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.widgetConfigDataStore by preferencesDataStore(name = "lekker_weertje_widget_bindings")

data class WidgetBinding(
    val appWidgetId: Int,
    val followActiveLocation: Boolean = true,
    val pinnedLocationId: String? = null,
    val isRefreshing: Boolean = false,
    val lastSyncError: String? = null,
    val revision: Long = 0L
)

/**
 * Per-widget instance configuration stored cleanly in DataStore keyed by [appWidgetId].
 * Supports both "follow active app location" and pinned favorite/saved locations.
 */
class WidgetConfigStore(private val context: Context) {

    private fun followKey(id: Int) = booleanPreferencesKey("w_${id}_follow_active")
    private fun pinnedLocationKey(id: Int) = stringPreferencesKey("w_${id}_pinned_loc")
    private fun refreshingKey(id: Int) = booleanPreferencesKey("w_${id}_refreshing")
    private fun errorKey(id: Int) = stringPreferencesKey("w_${id}_error")
    private fun revisionKey(id: Int) = longPreferencesKey("w_${id}_rev")

    suspend fun getBinding(appWidgetId: Int): WidgetBinding {
        val prefs = context.widgetConfigDataStore.data.first()
        return decodeBinding(prefs, appWidgetId)
    }

    suspend fun saveLocationBinding(
        appWidgetId: Int,
        followActiveLocation: Boolean,
        pinnedLocationId: String?
    ) {
        context.widgetConfigDataStore.edit { prefs ->
            prefs[followKey(appWidgetId)] = followActiveLocation
            if (followActiveLocation || pinnedLocationId.isNullOrBlank()) {
                prefs.remove(pinnedLocationKey(appWidgetId))
            } else {
                prefs[pinnedLocationKey(appWidgetId)] = pinnedLocationId
            }
            prefs.remove(errorKey(appWidgetId))
            prefs[revisionKey(appWidgetId)] = (prefs[revisionKey(appWidgetId)] ?: 0L) + 1L
        }
    }

    suspend fun setRefreshing(
        appWidgetId: Int,
        isRefreshing: Boolean,
        errorMessage: String? = null
    ) {
        context.widgetConfigDataStore.edit { prefs ->
            prefs[refreshingKey(appWidgetId)] = isRefreshing
            if (errorMessage.isNullOrBlank()) {
                prefs.remove(errorKey(appWidgetId))
            } else {
                prefs[errorKey(appWidgetId)] = errorMessage
            }
            prefs[revisionKey(appWidgetId)] = (prefs[revisionKey(appWidgetId)] ?: 0L) + 1L
        }
    }

    suspend fun bumpRevision(appWidgetIds: Collection<Int>) {
        if (appWidgetIds.isEmpty()) return
        context.widgetConfigDataStore.edit { prefs ->
            appWidgetIds.forEach { id ->
                prefs[refreshingKey(id)] = false
                prefs[revisionKey(id)] = (prefs[revisionKey(id)] ?: 0L) + 1L
            }
        }
    }

    suspend fun removeBindings(appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        context.widgetConfigDataStore.edit { prefs ->
            appWidgetIds.forEach { id ->
                prefs.remove(followKey(id))
                prefs.remove(pinnedLocationKey(id))
                prefs.remove(refreshingKey(id))
                prefs.remove(errorKey(id))
                prefs.remove(revisionKey(id))
            }
        }
    }

    suspend fun getBindingsForIds(appWidgetIds: Collection<Int>): Map<Int, WidgetBinding> {
        val prefs = context.widgetConfigDataStore.data.first()
        return appWidgetIds.associateWith { decodeBinding(prefs, it) }
    }

    private fun decodeBinding(prefs: Preferences, appWidgetId: Int): WidgetBinding {
        val pinned = prefs[pinnedLocationKey(appWidgetId)]
        val follow = prefs[followKey(appWidgetId)] ?: pinned.isNullOrBlank()
        return WidgetBinding(
            appWidgetId = appWidgetId,
            followActiveLocation = follow,
            pinnedLocationId = pinned,
            isRefreshing = prefs[refreshingKey(appWidgetId)] ?: false,
            lastSyncError = prefs[errorKey(appWidgetId)],
            revision = prefs[revisionKey(appWidgetId)] ?: 0L
        )
    }
}
