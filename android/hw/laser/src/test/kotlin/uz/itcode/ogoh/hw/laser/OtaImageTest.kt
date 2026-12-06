package uz.itcode.ogoh.hw.laser

import java.security.MessageDigest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class OtaImageTest {
    private fun firmware(size: Int) = ByteArray(size) { (it * 31 + 7).toByte() }.also { it[0] = 0xE9.toByte() }

    @Test
    fun `file checks`() {
        assertEquals(OtaImage.Check.Empty, OtaImage.check(ByteArray(0)))
        assertEquals(OtaImage.Check.NotFirmware, OtaImage.check(ByteArray(10)))
        assertEquals(OtaImage.Check.TooLarge, OtaImage.check(firmware(OtaImage.MAX_SIZE + 1)))
        assertTrue(OtaImage.check(firmware(1000)) is OtaImage.Check.Ok)
    }

    @Test
    fun `begin carries size and sha256`() {
        val bytes = firmware(10_000)
        val image = (OtaImage.check(bytes) as OtaImage.Check.Ok).image

        val begin = image.begin()

        assertEquals(37, begin.size)
        assertEquals(1, begin[0].toInt())
        assertEquals(10_000L, littleEndian(begin).apply { position(1) }.u32())
        assertArrayEquals(MessageDigest.getInstance("SHA-256").digest(bytes), begin.copyOfRange(5, 37))
    }

    @Test
    fun `chunks fit the mtu, are numbered and rebuild the file`() {
        val bytes = firmware(10_000)
        val chunks = (OtaImage.check(bytes) as OtaImage.Check.Ok).image.chunks(mtu = 247)

        assertEquals(42, chunks.size) // 242 data bytes each
        assertTrue(chunks.all { it.size <= 244 })
        assertEquals(listOf(0, 1, 41), listOf(0, 1, 41).map { littleEndian(chunks[it]).u16() })
        val rebuilt = chunks.fold(ByteArray(0)) { acc, c -> acc + c.copyOfRange(2, c.size) }
        assertArrayEquals(bytes, rebuilt)
    }

    @Test
    fun `responses`() {
        val response = OtaResponse.parse(byteArrayOf(16, 0, 0x10, 0x27, 0, 0))

        assertEquals(OtaResponse(OtaOp.PROGRESS, OtaStatus.OK, 10_000), response)
        assertEquals(OtaStatus.BAD_IMAGE, OtaResponse.parse(byteArrayOf(2, 7, 0, 0, 0, 0))?.status)
    }
}
