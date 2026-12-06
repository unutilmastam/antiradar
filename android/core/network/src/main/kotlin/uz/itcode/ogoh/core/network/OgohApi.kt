package uz.itcode.ogoh.core.network

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.ByteString.Companion.decodeBase64
import timber.log.Timber
import uz.itcode.ogoh.core.model.AppRelease
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.LiveSnapshot
import uz.itcode.ogoh.core.model.RegionInfo

/**
 * OGOH server API (docs/04-backend-api.md). Registers on first use, signs every request and
 * recovers once from a wrong clock (`clock_skew`) or a lost identity (`unauthorized`).
 *
 * @throws IOException no network or timeout
 * @throws ApiException any other failure
 */
// One public function per endpoint plus the signing helpers.
@Suppress("TooManyFunctions")
class OgohApi(
    private val client: OkHttpClient,
    private val config: ApiConfig,
    private val credentials: CredentialStore,
    private val clock: ServerClock,
) {
    private val registerLock = Mutex()

    /** Full snapshot of one country pack (04 §3.2). */
    suspend fun snapshot(country: String, etag: String?): SnapshotResult {
        val headers = etag?.let { mapOf("If-None-Match" to it) }.orEmpty()
        val response = signed("GET", "v1/cameras/snapshot?country=${country.code()}", null, headers)
        return response.use {
            when (it.code) {
                HTTP_NOT_MODIFIED -> SnapshotResult.NotModified
                else -> SnapshotResult.Data(WireFormat.snapshot(it.jsonBody(), it.header("ETag")))
            }
        }
    }

    suspend fun delta(country: String, since: Long): DeltaPayload =
        signed("GET", "v1/cameras/delta?since=$since&country=${country.code()}", null)
            .use { WireFormat.delta(it.jsonBody()) }

    /** Newest APK (04 §3.8): unsigned, works before registration; null until one is published. */
    suspend fun latestApp(): AppRelease? {
        val request = Request.Builder().url(config.baseUrl.resolve("v1/app/latest") ?: throw ApiException("Bad URL"))
            .get().build()
        return execute(request).checkSuccess().use {
            if (it.code == HTTP_NO_CONTENT) null else WireFormat.appRelease(it.jsonBody())
        }
    }

    /** Country packs the server offers (04 §3.2a). */
    suspend fun regions(): List<RegionInfo> = signed("GET", "v1/regions", null).use {
        WireFormat.regions(it.jsonBody())
    }

    /** Live events, candidates and verification picks within [radiusKm] (04 §3.4). */
    suspend fun live(point: GeoPoint, radiusKm: Int): LiveSnapshot {
        val query = "v1/live?lat=${coordinate(point.lat)}&lng=${coordinate(point.lng)}&r=$radiusKm"
        return signed("GET", query, null).use { LiveWire.snapshot(it.jsonBody()) }
    }

    /**
     * Posts an already-built JSON body (a queued report or vote) to [relative], e.g. `v1/reports`.
     * Sending the same `client_id` twice is safe: the server answers with the first result.
     */
    suspend fun send(relative: String, json: String): SendResult =
        signed("POST", relative, json.toByteArray(Charsets.UTF_8)).use { response ->
            val body = response.jsonBody()
            SendResult(
                // Telemetry answers `{"accepted": n}` without a status.
                status = body["status"]?.jsonPrimitive?.content ?: "accepted",
                objectId = body["object_id"]?.jsonPrimitive?.intOrNull,
            )
        }

    /** Signed request, retried once after re-registering or re-syncing the clock. */
    private suspend fun signed(
        method: String,
        relative: String,
        body: ByteArray?,
        headers: Map<String, String> = emptyMap(),
    ): Response {
        val url = config.baseUrl.resolve(relative) ?: throw ApiException("Bad URL $relative")
        var retried = false
        while (true) {
            val identity = ensureRegistered()
            val target = url.encodedPath + (url.encodedQuery?.let { "?$it" } ?: "")
            val ts = clock.nowSeconds()
            val bytes = body ?: ByteArray(0)
            val request = Request.Builder().url(url)
                .method(method, body?.toRequestBody(JSON))
                .header("X-Device-Id", identity.deviceId)
                .header("X-Timestamp", ts.toString())
                .header("X-Signature", RequestSigner.sign(identity.secret, method, target, ts, bytes))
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
        val retryAfter = header("Retry-After")?.toLongOrNull()
        throw ApiException("HTTP ${this.code} $code", this.code, retryAfterS = retryAfter)
    }

    private fun Response.jsonBody() = WireFormat.parseObject(body?.string() ?: throw ApiException("Empty body"))

    private companion object {
        const val HTTP_NO_CONTENT = 204
        const val HTTP_NOT_MODIFIED = 304
        const val HTTP_UNAUTHORIZED = 401
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}

private const val DEVICE_SECRET_BYTES = 32

/** 5 decimals ≈ 1 m: enough for a 30 km query and keeps the URL short. */
/** Only an ISO code goes into a URL. */
private fun String.code(): String = also { require(matches(ISO_CODE)) { "Not a country code: $this" } }

private val ISO_CODE = Regex("[A-Z]{2}")

private fun coordinate(value: Double): String = String.format(java.util.Locale.ROOT, "%.5f", value)

private fun JsonObject.requireString(key: String): String =
    this[key]?.jsonPrimitive?.content ?: throw ApiException("No $key")

private fun errorCode(response: Response): String = runCatching {
    WireFormat.parseObject(response.body?.string().orEmpty())["error"]
        ?.let { (it as? JsonObject)?.get("code")?.jsonPrimitive?.content }
}.getOrNull() ?: "unknown"

private fun decodeSecret(base64: String): ByteArray =
    base64.decodeBase64()?.toByteArray()?.takeIf { it.size == DEVICE_SECRET_BYTES }
        ?: throw ApiException("Bad device_secret")
