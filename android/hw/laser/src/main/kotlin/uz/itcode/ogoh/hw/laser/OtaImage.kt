package uz.itcode.ogoh.hw.laser

import java.security.MessageDigest

/**
 * A firmware file prepared for OTA (08 §4.6): checked, hashed and cut into OTA_DATA chunks
 * of `seq u16 + data` that fit the negotiated MTU.
 */
class OtaImage private constructor(val bytes: ByteArray, val sha256: ByteArray) {
    val size: Int get() = bytes.size

    fun begin(): ByteArray = littleEndian(1 + Int.SIZE_BYTES + sha256.size)
        .put(OtaOp.BEGIN.code.toByte())
        .putInt(size)
        .put(sha256)
        .array()

    /** Chunks for an ATT MTU of [mtu]: `mtu − 3` bytes per write, 2 of them the sequence number. */
    fun chunks(mtu: Int): List<ByteArray> {
        val data = (mtu - ATT_HEADER - SEQ_SIZE).coerceAtLeast(1)
        return (0 until size step data).mapIndexed { seq, offset ->
            val end = minOf(offset + data, size)
            littleEndian(SEQ_SIZE + end - offset)
                .putShort(seq.toShort()) // wraps at 65536, as the module expects
                .put(bytes, offset, end - offset)
                .array()
        }
    }

    sealed interface Check {
        data class Ok(val image: OtaImage) : Check

        data object Empty : Check

        data object TooLarge : Check

        /** Not an ESP32 app image (first byte is not 0xE9). */
        data object NotFirmware : Check
    }

    companion object {
        const val MAX_SIZE = 0x140000 // one app slot of the default 4 MB partition table
        const val ACK_EVERY = 16
        private const val IMAGE_MAGIC: Byte = 0xE9.toByte()
        private const val ATT_HEADER = 3
        private const val SEQ_SIZE = 2

        fun check(bytes: ByteArray): Check = when {
            bytes.isEmpty() -> Check.Empty
            bytes.size > MAX_SIZE -> Check.TooLarge
            bytes[0] != IMAGE_MAGIC -> Check.NotFirmware
            else -> Check.Ok(OtaImage(bytes, MessageDigest.getInstance("SHA-256").digest(bytes)))
        }
    }
}

enum class OtaOp(val code: Int) { BEGIN(1), END(2), ABORT(3), PROGRESS(16) }

/** OTA_CTRL notification (08 §4.6). */
data class OtaResponse(val op: OtaOp, val status: OtaStatus, val received: Long) {
    companion object {
        private const val SIZE = 6

        fun parse(bytes: ByteArray): OtaResponse? {
            if (bytes.size < SIZE) return null
            val buf = littleEndian(bytes)
            val code = buf.u8()
            val op = OtaOp.entries.firstOrNull { it.code == code }
            val status = OtaStatus.entries.getOrNull(buf.u8())
            val received = buf.u32()
            return if (op != null && status != null) OtaResponse(op, status, received) else null
        }
    }
}

enum class OtaStatus { OK, BUSY, BAD_SIZE, FLASH_ERROR, HASH_MISMATCH, BAD_SEQUENCE, NOT_STARTED, BAD_IMAGE }
