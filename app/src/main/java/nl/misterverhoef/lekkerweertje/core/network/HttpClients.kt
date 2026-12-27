package nl.misterverhoef.lekkerweertje.core.network

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object NetworkConfig {
    const val USER_AGENT = "LekkerWeertje/0.3.0 (Android; European Weather App)"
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
): String = suspendCancellableCoroutine { cont ->
    val requestBuilder = Request.Builder().url(url).get()
    headers.forEach { (key, value) -> requestBuilder.header(key, value) }
    val call = newCall(requestBuilder.build())
    cont.invokeOnCancellation {
        call.cancel()
    }
    call.enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (cont.isActive) {
                cont.resumeWithException(e)
            }
        }

        override fun onResponse(call: Call, response: Response) {
            response.use { resp ->
                if (!cont.isActive) return
                if (!resp.isSuccessful) {
                    cont.resumeWithException(IOException("HTTP ${resp.code} voor ${resp.request.url.host}"))
                    return
                }
                val bodyStr = try {
                    resp.body?.string()
                } catch (e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                    return
                }
                if (bodyStr == null) {
                    cont.resumeWithException(IOException("Leeg antwoord van server"))
                } else {
                    cont.resume(bodyStr)
                }
            }
        }
    })
}
