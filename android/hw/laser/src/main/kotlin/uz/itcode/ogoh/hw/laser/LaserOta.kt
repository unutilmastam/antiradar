package uz.itcode.ogoh.hw.laser

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

/** How a firmware update ended. */
sealed interface OtaResult {
    data object Success : OtaResult

    data object NotConnected : OtaResult

    data object Timeout : OtaResult

    data object WriteFailed : OtaResult

    data class Refused(val status: OtaStatus) : OtaResult
}

/**
 * The phone side of 08 §4.6: BEGIN, numbered chunks with an acknowledgement every 16, END.
 * The module checks SHA-256 and reboots into the new image.
 */
internal class LaserOta(private val responses: Channel<OtaResponse>) {
    private class Failure(val result: OtaResult) : Exception()

    suspend fun run(session: GattSession, image: OtaImage, onProgress: (Float) -> Unit): OtaResult = try {
        while (responses.tryReceive().isSuccess) Unit // stale answers of an earlier attempt
        send(session, LaserUuids.OTA_CTRL, image.begin(), withResponse = true)
        expect(OtaOp.BEGIN, BEGIN_TIMEOUT_MS)
        val chunks = image.chunks(session.mtu)
        chunks.forEachIndexed { i, chunk ->
            send(session, LaserUuids.OTA_DATA, chunk, withResponse = false)
            if ((i + 1) % OtaImage.ACK_EVERY == 0 || i == chunks.lastIndex) {
                val progress = expect(OtaOp.PROGRESS, ACK_TIMEOUT_MS)
                onProgress(progress.received.toFloat() / image.size)
            }
        }
        send(session, LaserUuids.OTA_CTRL, byteArrayOf(OtaOp.END.code.toByte()), withResponse = true)
        expect(OtaOp.END, END_TIMEOUT_MS)
        OtaResult.Success
    } catch (e: Failure) {
        session.write(LaserUuids.OTA_CTRL, byteArrayOf(OtaOp.ABORT.code.toByte()))
        e.result
    }

    private suspend fun send(session: GattSession, uuid: java.util.UUID, value: ByteArray, withResponse: Boolean) {
        if (!session.write(uuid, value, withResponse)) throw Failure(OtaResult.WriteFailed)
    }

    /** The next answer for [op]; any error answer ends the update. */
    private suspend fun expect(op: OtaOp, timeoutMs: Long): OtaResponse {
        val response = withTimeoutOrNull(timeoutMs) {
            var r = responses.receive()
            while (r.op != op && r.status == OtaStatus.OK) r = responses.receive()
            r
        } ?: throw Failure(OtaResult.Timeout)
        if (response.status != OtaStatus.OK) throw Failure(OtaResult.Refused(response.status))
        return response
    }

    private companion object {
        const val BEGIN_TIMEOUT_MS = 10_000L
        const val ACK_TIMEOUT_MS = 5_000L
        const val END_TIMEOUT_MS = 30_000L
    }
}
