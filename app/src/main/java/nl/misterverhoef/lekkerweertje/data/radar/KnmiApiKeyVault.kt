package nl.misterverhoef.lekkerweertje.data.radar

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Device-local encrypted storage for the user's KNMI credential.
 * The key material is protected by Android Keystore and the preference contains
 * only an AES-GCM encrypted payload (IV + ciphertext).
 */
internal object KnmiApiKeyVault {
    private const val PREFS = "weather_settings"
    private const val PREF_KEY = "knmi_api_key_ciphertext"
    private const val KEY_ALIAS = "lekker_weertje_knmi_api_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun get(context: Context): String? {
        val encoded = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(PREF_KEY, null)
            ?: return null
        return runCatching {
            val packed = Base64.decode(encoded, Base64.NO_WRAP)
            require(packed.size > IV_BYTES)
            val iv = packed.copyOfRange(0, IV_BYTES)
            val ciphertext = packed.copyOfRange(IV_BYTES, packed.size)
            Cipher.getInstance(TRANSFORMATION).run {
                init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, iv))
                doFinal(ciphertext).toString(Charsets.UTF_8).trim().takeIf { it.isNotEmpty() }
            }
        }.getOrNull()
    }

    /** Returns null for a valid WMS credential, otherwise a concise user-facing failure. */
    fun validate(context: Context, value: String): String? {
        val clean = value.trim()
        if (clean.isEmpty()) return "Voer eerst een API-key in."
        return try {
            val request = Request.Builder()
                .url("https://api.dataplatform.knmi.nl/wms/adaguc-server?DATASET=radar_forecast_2.0a&SERVICE=WMS&REQUEST=GetCapabilities&VERSION=1.1.1")
                .header("Authorization", clean)
                .header("User-Agent", "LekkerWeertje-Android (KNMI WMS credential check)")
                .get().build()
            OkHttpClient.Builder().connectTimeout(12, TimeUnit.SECONDS).readTimeout(12, TimeUnit.SECONDS).build().newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                when {
                    response.code == 401 || response.code == 403 -> "KNMI weigert deze key (HTTP ${response.code}). Controleer of dit een WMS-key is."
                    !response.isSuccessful -> "KNMI-validatie mislukt: HTTP ${response.code}."
                    body.contains("Exception", ignoreCase = true) && !body.contains("WMS_Capabilities", ignoreCase = true) -> "KNMI accepteert de aanvraag niet; controleer key en WMS-rechten."
                    body.contains("WMS_Capabilities", ignoreCase = true) || body.contains("<Capability", ignoreCase = true) -> null
                    else -> "KNMI antwoordde onverwacht. Key niet opgeslagen."
                }
            }
        } catch (_: Exception) {
            "KNMI-key kon niet worden gecontroleerd. Controleer internetverbinding en probeer opnieuw."
        }
    }

    fun save(context: Context, value: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val clean = value.trim()
        if (clean.isEmpty()) {
            prefs.edit().remove(PREF_KEY).apply()
            return
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.iv + cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
        prefs.edit().putString(PREF_KEY, Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }

    private fun secretKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
