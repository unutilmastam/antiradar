package uz.itcode.ogoh.core.network

import java.util.Base64
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class OgohApiTest {
    private val server = MockWebServer()
    private val store = MemoryStore()
    private var localMillis = 1_733_400_000_000L
    private val clock = ServerClock { localMillis }
    private lateinit var api: OgohApi

    private val secret = ByteArray(32) { 7 }
    private val registerOk = MockResponse().setBody(
        """{"device_id":"d_test","device_secret":"${Base64.getEncoder().encodeToString(secret)}","trust":0.5}""",
    )
    private val emptyDelta = MockResponse().setBody("""{"version":4,"upserts":[],"deletes":[],"full_required":false}""")

    @BeforeEach
    fun setUp() {
        server.start()
        api = OgohApi(OkHttpClient(), ApiConfig(server.url("/"), "0.0.1", 29, "MTK"), store, clock)
    }

    @AfterEach
    fun tearDown() = server.shutdown()

    private fun RecordedRequest.signatureValid(key: ByteArray): Boolean {
        val ts = requireNotNull(getHeader("X-Timestamp")).toLong()
        val target = requestUrl?.let { it.encodedPath + (it.encodedQuery?.let { q -> "?$q" } ?: "") }.orEmpty()
        return getHeader("X-Signature") == RequestSigner.sign(key, method.orEmpty(), target, ts, body.readByteArray())
    }

    @Test
    fun `registers once, then signs every request`() = runTest {
        server.enqueue(registerOk)
        server.enqueue(emptyDelta)
        server.enqueue(emptyDelta)

        api.delta(3)
        api.delta(4)

        val register = server.takeRequest()
        assertEquals("/v1/devices/register", register.path)
        val body = register.body.readUtf8()
        assertEquals(true, body.contains(store.installId()) && body.contains("\"platform\":\"android\""))
        val first = server.takeRequest()
        assertEquals("/v1/cameras/delta?since=3", first.path)
        assertEquals("d_test", first.getHeader("X-Device-Id"))
        assertEquals(true, first.signatureValid(secret))
        assertEquals("/v1/cameras/delta?since=4", server.takeRequest().path)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `clock skew is fixed from the Date header and retried`() = runTest {
        store.save(Credentials("d_test", secret))
        localMillis = 1_700_000_000_000L // device clock far behind
        server.enqueue(
            MockResponse().setResponseCode(401)
                .setHeader("Date", "Thu, 05 Dec 2024 12:00:00 GMT")
                .setBody("""{"error":{"code":"clock_skew","message":"x"}}"""),
        )
        server.enqueue(emptyDelta)

        api.delta(3)

        server.takeRequest()
        val retry = server.takeRequest()
        assertEquals(1_733_400_000L, requireNotNull(retry.getHeader("X-Timestamp")).toLong())
        assertEquals("d_test", store.load()?.deviceId, "identity kept")
    }

    @Test
    fun `unknown device registers again once`() = runTest {
        store.save(Credentials("d_old", ByteArray(32)))
        server.enqueue(
            MockResponse().setResponseCode(401).setBody("""{"error":{"code":"unauthorized","message":"x"}}"""),
        )
        server.enqueue(registerOk)
        server.enqueue(emptyDelta)

        api.delta(3)

        assertEquals("/v1/cameras/delta?since=3", server.takeRequest().path)
        assertEquals("/v1/devices/register", server.takeRequest().path)
        assertEquals(true, server.takeRequest().signatureValid(secret))
        assertEquals("d_test", store.load()?.deviceId)
    }

    @Test
    fun `second 401 gives up`() = runTest {
        store.save(Credentials("d_old", ByteArray(32)))
        val unauthorized = MockResponse().setResponseCode(
            401,
        ).setBody("""{"error":{"code":"unauthorized","message":"x"}}""")
        server.enqueue(unauthorized)
        server.enqueue(registerOk)
        server.enqueue(unauthorized)

        val error = assertInstanceOf(ApiException::class.java, runCatching { api.delta(3) }.exceptionOrNull())
        assertEquals(401, error.status)
    }

    @Test
    fun `snapshot sends If-None-Match and understands 304`() = runTest {
        store.save(Credentials("d_test", secret))
        server.enqueue(MockResponse().setResponseCode(304).setHeader("ETag", "\"v4\""))

        assertEquals(SnapshotResult.NotModified, api.snapshot("\"v4\""))
        assertEquals("\"v4\"", server.takeRequest().getHeader("If-None-Match"))
    }

    @Test
    fun `server error is an ApiException with status`() = runTest {
        store.save(Credentials("d_test", secret))
        server.enqueue(
            MockResponse().setResponseCode(500).setBody("""{"error":{"code":"server_error","message":"x"}}"""),
        )

        val error = assertInstanceOf(ApiException::class.java, runCatching { api.snapshot(null) }.exceptionOrNull())
        assertEquals(500, error.status)
        assertNull(error.cause)
    }

    private class MemoryStore : CredentialStore {
        private var saved: Credentials? = null

        override fun installId() = "3f2504e0-4f89-41d3-9a0c-0305e82c3301"

        override fun load() = saved

        override fun save(credentials: Credentials) {
            saved = credentials
        }

        override fun clear() {
            saved = null
        }
    }
}
