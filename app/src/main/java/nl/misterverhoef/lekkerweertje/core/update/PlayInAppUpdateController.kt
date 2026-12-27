package nl.misterverhoef.lekkerweertje.core.update

import android.content.Context
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Play-compliant wrapper around Google Play In-App Updates (Flexible flow).
 *
 * When the APK was installed via GitHub Pages/Releases (not managed by Google Play),
 * Play Core returns an expected error (e.g. ERROR_APP_NOT_OWNED) which this controller
 * gracefully maps to [PlayUpdateState.Unavailable] so the hybrid coordinator seamlessly
 * falls back to the GitHub + In-App Custom Tab channel.
 */
class PlayInAppUpdateController(context: Context) {

    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(context.applicationContext)

    private val _state = MutableStateFlow<PlayUpdateState>(PlayUpdateState.Idle)
    val state: StateFlow<PlayUpdateState> = _state.asStateFlow()

    @Volatile
    private var latestUpdateInfo: AppUpdateInfo? = null

    @Volatile
    private var listenerRegistered: Boolean = false

    private val installStateListener = InstallStateUpdatedListener { installState ->
        when (installState.installStatus()) {
            InstallStatus.PENDING -> {
                _state.value = PlayUpdateState.Downloading(
                    bytesDownloaded = 0L,
                    totalBytesToDownload = installState.totalBytesToDownload()
                )
            }

            InstallStatus.DOWNLOADING -> {
                _state.value = PlayUpdateState.Downloading(
                    bytesDownloaded = installState.bytesDownloaded(),
                    totalBytesToDownload = installState.totalBytesToDownload()
                )
            }

            InstallStatus.DOWNLOADED -> {
                _state.value = PlayUpdateState.Downloaded
            }

            InstallStatus.INSTALLING -> {
                _state.value = PlayUpdateState.Installing
            }

            InstallStatus.INSTALLED -> {
                latestUpdateInfo = null
                _state.value = PlayUpdateState.Idle
            }

            InstallStatus.CANCELED -> {
                // Keep update available if we still hold a valid AppUpdateInfo
                val cached = latestUpdateInfo
                _state.value = if (cached != null) {
                    PlayUpdateState.Available(
                        availableVersionCode = cached.availableVersionCode(),
                        stalenessDays = cached.clientVersionStalenessDays()
                    )
                } else {
                    PlayUpdateState.Idle
                }
            }

            InstallStatus.FAILED -> {
                _state.value = PlayUpdateState.Failed("Google Play-update kon niet worden voltooid. Probeer het opnieuw.")
            }

            else -> Unit
        }
    }

    fun registerListener() {
        if (!listenerRegistered) {
            runCatching {
                appUpdateManager.registerListener(installStateListener)
                listenerRegistered = true
            }.onFailure { err ->
                Log.w(TAG, "Unable to register Play install listener: ${err.message}")
            }
        }
    }

    fun unregisterListener() {
        if (listenerRegistered) {
            runCatching {
                appUpdateManager.unregisterListener(installStateListener)
            }
            listenerRegistered = false
        }
    }

    /**
     * Checks Google Play for an available Flexible update or an already-downloaded update.
     * Returns the resolved [PlayUpdateState].
     */
    suspend fun checkForPlayUpdate(): PlayUpdateState {
        // Don't clobber an active download or ready-to-restart state
        val current = _state.value
        if (current is PlayUpdateState.Downloading || current is PlayUpdateState.Downloaded || current is PlayUpdateState.Installing) {
            return current
        }

        _state.value = PlayUpdateState.Checking
        return suspendCancellableCoroutine { cont ->
            try {
                appUpdateManager.appUpdateInfo
                    .addOnSuccessListener { info ->
                        val resolved = mapAppUpdateInfo(info)
                        _state.value = resolved
                        if (cont.isActive) cont.resume(resolved)
                    }
                    .addOnFailureListener { err ->
                        // Expected on sideloaded / GitHub APKs or devices without Play Store
                        Log.d(TAG, "Play In-App Updates not available on this install: ${err.message}")
                        latestUpdateInfo = null
                        _state.value = PlayUpdateState.Unavailable
                        if (cont.isActive) cont.resume(PlayUpdateState.Unavailable)
                    }
            } catch (e: Exception) {
                Log.d(TAG, "Play In-App Updates check skipped: ${e.message}")
                latestUpdateInfo = null
                _state.value = PlayUpdateState.Unavailable
                if (cont.isActive) cont.resume(PlayUpdateState.Unavailable)
            }
        }
    }

    /**
     * Called in Activity.onResume() to detect a Flexible update that finished downloading
     * while the user was away or switching apps.
     */
    fun refreshPendingInstallState() {
        runCatching {
            appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
                when (info.installStatus()) {
                    InstallStatus.DOWNLOADED -> _state.value = PlayUpdateState.Downloaded
                    InstallStatus.INSTALLING -> _state.value = PlayUpdateState.Installing
                    InstallStatus.DOWNLOADING -> _state.value = PlayUpdateState.Downloading(
                        bytesDownloaded = info.bytesDownloaded(),
                        totalBytesToDownload = info.totalBytesToDownload()
                    )
                    else -> Unit
                }
            }
        }
    }

    /**
     * Launches the official Google Play Flexible update sheet inside the app.
     */
    fun startFlexibleUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>): Boolean {
        val info = latestUpdateInfo ?: return false
        return runCatching {
            val options = AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build()
            appUpdateManager.startUpdateFlowForResult(info, launcher, options)
        }.onFailure { err ->
            Log.w(TAG, "Failed to start Play Flexible update flow: ${err.message}")
            _state.value = PlayUpdateState.Failed("Kon Google Play-updatevenster niet openen.")
        }.getOrDefault(false)
    }

    /**
     * Triggers app restart & installation after [PlayUpdateState.Downloaded].
     */
    fun completeUpdate() {
        runCatching {
            _state.value = PlayUpdateState.Installing
            appUpdateManager.completeUpdate()
        }.onFailure { err ->
            Log.w(TAG, "Failed to complete Play update: ${err.message}")
            _state.value = PlayUpdateState.Failed("Kon update niet voltooien. Probeer de app opnieuw te starten.")
        }
    }

    private fun mapAppUpdateInfo(info: AppUpdateInfo): PlayUpdateState {
        return when {
            info.installStatus() == InstallStatus.DOWNLOADED -> {
                latestUpdateInfo = info
                PlayUpdateState.Downloaded
            }

            info.installStatus() == InstallStatus.INSTALLING -> {
                latestUpdateInfo = info
                PlayUpdateState.Installing
            }

            info.installStatus() == InstallStatus.DOWNLOADING -> {
                latestUpdateInfo = info
                PlayUpdateState.Downloading(
                    bytesDownloaded = info.bytesDownloaded(),
                    totalBytesToDownload = info.totalBytesToDownload()
                )
            }

            info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> {
                latestUpdateInfo = info
                PlayUpdateState.Available(
                    availableVersionCode = info.availableVersionCode(),
                    stalenessDays = info.clientVersionStalenessDays()
                )
            }

            else -> {
                latestUpdateInfo = null
                PlayUpdateState.Idle
            }
        }
    }

    private companion object {
        const val TAG = "PlayInAppUpdate"
    }
}
