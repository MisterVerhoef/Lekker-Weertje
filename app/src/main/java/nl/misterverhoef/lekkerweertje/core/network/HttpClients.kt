package nl.misterverhoef.lekkerweertje.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

object NetworkConfig {
    const val USER_AGENT = "LekkerWeertje/0.2.0 (Android; European Weather App)"
    const val KNMI_API_HOST = "api.dataplatform.knmi.nl"

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun createOkHttpClient(): OkHttpClient {
        val dispatcher = okhttp3.Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 14
        }
        return OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(okhttp3.ConnectionPool(16, 5, TimeUnit.MINUTES))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val original = chain.request()
                val builder = original.newBuilder()
                    .header("User-Agent", USER_AGENT)
                    .header("Accept-Language", "nl-NL,nl;q=0.9,en;q=0.7")

                // Attach KNMI WMS Authorization header ONLY for KNMI WMS tile requests (never other hosts)
                if (original.header("Authorization") == null &&
                    original.url.host.equals(KNMI_API_HOST, ignoreCase = true) &&
                    original.url.encodedPath.startsWith("/wms/") &&
                    KnmiSecrets.hasWmsKey
                ) {
                    builder.header("Authorization", KnmiSecrets.wmsApiKey)
                }
                chain.proceed(builder.build())
            }
            .build()
    }
}

suspend fun OkHttpClient.getBodyString(
    url: String,
    headers: Map<String, String> = emptyMap()
): String = withContext(Dispatchers.IO) {
    val requestBuilder = Request.Builder().url(url).get()
    headers.forEach { (key, value) -> requestBuilder.header(key, value) }
    newCall(requestBuilder.build()).execute().use { response ->
        if (!response.isSuccessful) {
            throw IOException("HTTP ${response.code} voor ${response.request.url.host}")
        }
        response.body?.string() ?: throw IOException("Leeg antwoord van server")
    }
}
