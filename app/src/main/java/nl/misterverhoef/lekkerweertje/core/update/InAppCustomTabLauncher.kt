package nl.misterverhoef.lekkerweertje.core.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.util.Log
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import nl.misterverhoef.lekkerweertje.core.network.AppVersionComparator

/**
 * Opens verified HTTPS update URLs inside a dark OLED-themed Android Custom Tab
 * so users stay inside Lekker Weertje? without context-switching to a standalone browser app.
 *
 * Strictly Play-policy compliant: never downloads or installs APKs inside app code.
 */
object InAppCustomTabLauncher {

    private const val TAG = "InAppCustomTabLauncher"
    private val OLED_TOOLBAR_COLOR = Color.parseColor("#07101F")
    private val OLED_SECONDARY_COLOR = Color.parseColor("#0D1B2E")

    fun openUrl(context: Context, rawUrl: String): Boolean {
        val url = rawUrl.trim()
        if (!AppVersionComparator.isSafeHttpsUrl(url)) {
            Log.w(TAG, "Blocked unsafe non-HTTPS update URL")
            return false
        }
        val uri = Uri.parse(url)

        val darkSchemeParams = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(OLED_TOOLBAR_COLOR)
            .setSecondaryToolbarColor(OLED_SECONDARY_COLOR)
            .setNavigationBarColor(OLED_TOOLBAR_COLOR)
            .build()

        val customTabsIntent = CustomTabsIntent.Builder()
            .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
            .setDefaultColorSchemeParams(darkSchemeParams)
            .setShowTitle(true)
            .setUrlBarHidingEnabled(true)
            .setShareState(CustomTabsIntent.SHARE_STATE_ON)
            .build()

        return try {
            customTabsIntent.launchUrl(context, uri)
            true
        } catch (e: ActivityNotFoundException) {
            openExternalFallback(context, uri)
        } catch (e: Exception) {
            Log.w(TAG, "Custom Tab launch failed (${e.message}), falling back to ACTION_VIEW")
            openExternalFallback(context, uri)
        }
    }

    private fun openExternalFallback(context: Context, uri: Uri): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to open URL fallback: ${e.message}")
            false
        }
    }
}
