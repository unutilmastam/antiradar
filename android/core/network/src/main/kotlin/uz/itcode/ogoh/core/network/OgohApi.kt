package uz.itcode.ogoh.core.network

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.ByteString.Companion.decodeBase64
import timber.log.Timber

/**
 * OGOH server API (docs/04-backend-api.md). Registers on first use, signs every request and
 * recovers once from a wrong clock (`clock_skew`) or a lost identity (`unauthorized`).
 *
 * @throws IOException no network or timeout
 * @throws ApiException any other failure
 */
class OgohApi(
    private val client: OkHttpClient,
    private val config: ApiConfig,
    private val credentials: CredentialStore,
    private val clock: ServerClock,
) {
    private val registerLock = Mutex()

    suspend fun snapshot(etag: String?): SnapshotResult {
        val response = signedGet("v1/cameras/snapshot", etag?.let { mapOf("If-None-Match" to it) }.orEmpty())
        return response.use {
            when (it.code) {
                HTTP_NOT_MODIFIED -> SnapshotResult.NotModified
                else -> SnapshotResult.Data(WireFormat.snapshot(it.jsonBody(), it.header("ETag")))
            }
        }
    }

    suspend fun delta(since: Long): DeltaPayload =
        signedGet("v1/cameras/delta?since=$since").use { WireFormat.delta(it.jsonBody()) }

    /** Signed GET, retried once after re-registering or re-syncing the clock. */
    private suspend fun signedGet(relative: String, headers: Map<String, String> = emptyMap()): Response {
        val url = config.baseUrl.resolve(relative) ?: throw ApiException("Bad URL $relative")
        var retried = false
        while (true) {
            val identity = ensureRegistered()
            val target = url.encodedPath + (url.encodedQuery?.let { "?$it" } ?: "")
            val ts = clock.nowSeconds()
            val request = Request.Builder().url(url).get()
                .header("X-Device-Id", identity.deviceId)
                .header("X-Timestamp", ts.toString())
                .header("X-Signature", RequestSigner.sign(identity.secret, "GET", target, ts, ByteArray(0)))
                .apply { headers.forEach { (name, value) -> header(name, value) } }
                .build()
            val response = execute(request)
            if (response.code != HTTP_UNAUTHORIZED) return response.checkSuccess()

            val code = response.use { errorCode(it) }
            if (retried) throw ApiException("Unauthorized after retry: $code", HTTP_UNAUTHORIZED)
            retried = true
            if (code != "clock_skew") {
                Timber.w("Server does not know this device (%s); registering again", code)
                credentials.clear()
            }
        }
    }

    private suspend fun ensureRegistered(): Credentials = registerLock.withLock {
        credentials.load() ?: register().also { credentials.save(it) }
    }

    private suspend fun register(): Credentials {
        val body = buildJsonObject {
            put("install_id", credentials.installId())
            put("platform", "android")
            put("os", config.osVersion)
            put("model", config.model)
            put("app_version", config.appVersion)
        }.toString().toRequestBody(JSON)
        val url = config.baseUrl.resolve("v1/devices/register") ?: throw ApiException("Bad URL")
        return execute(Request.Builder().url(url).post(body).build()).checkSuccess().use { response ->
            val json = response.jsonBody()
            Credentials(json.requireString("device_id"), decodeSecret(json.requireString("device_secret")))
        }
    }

    private suspend fun execute(request: Request): Response = withContext(Dispatchers.IO) {
        client.newCall(request).execute().also { response ->
            response.headers.getDate("Date")?.let { clock.onServerDate(it.time) }
        }
    }

    private fun Response.checkSuccess(): Response {
        if (isSuccessful || code == HTTP_NOT_MODIFIED) return this
        val code = use { errorCode(it) }
        throw ApiException("HTTP ${this.code} $code", this.code)
    }

    private fun Response.jsonBody() = WireFormat.parseObject(body?.string() ?: throw ApiException("Empty body"))

    private companion object {
        const val HTTP_NOT_MODIFIED = 304
        const val HTTP_UNAUTHORIZED = 401
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}

private const val DEVICE_SECRET_BYTES = 32

private fun JsonObject.requireString(key: String): String =
    this[key]?.jsonPrimitive?.content ?: throw ApiException("No $key")

private fun errorCode(response: Response): String = runCatching {
    WireFormat.parseObject(response.body?.string().orEmpty())["error"]
        ?.let { (it as? JsonObject)?.get("code")?.jsonPrimitive?.content }
}.getOrNull() ?: "unknown"

private fun decodeSecret(base64: String): ByteArray =
    base64.decodeBase64()?.toByteArray()?.takeIf { it.size == DEVICE_SECRET_BYTES }
        ?: throw ApiException("Bad device_secret")
