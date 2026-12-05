package uz.itcode.ogoh.core.network

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Vectors shared with backend/tests/SecurityTest.php: client and server must agree byte for byte. */
class RequestSignerTest {
    @Test
    fun `matches the server vectors`() {
        assertEquals(
            "f456b4dec7a2d5decd118b28be7b807b0e73dd4c2957f456d58a86032b322e5b",
            RequestSigner.sign(ByteArray(32) { 1 }, "GET", "/v1/cameras/delta?since=18200", 1733400000, ByteArray(0)),
        )
        assertEquals(
            "b36730aac8a2ef7a95d4d8c418e6019fcc1aa1cf5ed70189739e4383598c351a",
            RequestSigner.sign(
                ByteArray(32) {
                    0xab.toByte()
                },
                "POST",
                "/v1/reports",
                1733401900,
                """{"a":1}""".toByteArray(),
            ),
        )
    }

    @Test
    fun `canonical string uses the sha256 of an empty body`() {
        assertEquals(
            "GET\n/v1/x\n1\ne3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            RequestSigner.canonical("get", "/v1/x", 1, ByteArray(0)),
        )
    }
}
