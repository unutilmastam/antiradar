package uz.itcode.ogoh.hw.laser

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import uz.itcode.ogoh.core.model.ExternalSignal
import uz.itcode.ogoh.core.model.LaserSensor
import uz.itcode.ogoh.core.model.SignalKind

/** GATT layout of the module (docs/ble-uuids.md). */
object LaserUuids {
    val SERVICE: UUID = uuid("0000")
    val EVENT: UUID = uuid("0001")
    val STATUS: UUID = uuid("0002")
    val CONFIG: UUID = uuid("0003")
    val COMMAND: UUID = uuid("0004")
    val RAW: UUID = uuid("0005")
    val OTA_CTRL: UUID = uuid("0006")
    val OTA_DATA: UUID = uuid("0007")

    /** Client Characteristic Configuration descriptor (enables notifications). */
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private fun uuid(suffix: String): UUID = UUID.fromString("DBAA$suffix-E723-40D0-9FA7-0D910D92CA9D")
}

/** STATUS (08 §4.2). [vinMv] 0 means the board does not measure the supply. */
data class ModuleStatus(
    val armed: Boolean,
    val learning: Boolean,
    val ota: Boolean,
    val vinMv: Int,
    val tempC: Int,
    val threshold: Int,
    val firmware: FirmwareVersion,
)

/** `fw_build`: `major << 11 | minor << 6 | patch` (08 §4.2). */
data class FirmwareVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<FirmwareVersion> {
    val code: Int get() = major shl MAJOR_SHIFT or (minor shl MINOR_SHIFT) or patch

    override fun compareTo(other: FirmwareVersion): Int = code.compareTo(other.code)

    override fun toString() = "$major.$minor.$patch"

    companion object {
        private const val MAJOR_SHIFT = 11
        private const val MINOR_SHIFT = 6
        private const val FIVE_BITS = 0x1F
        private const val SIX_BITS = 0x3F

        fun of(code: Int) = FirmwareVersion(
            code shr MAJOR_SHIFT and FIVE_BITS,
            code shr MINOR_SHIFT and FIVE_BITS,
            code and SIX_BITS,
        )
    }
}

/** CONFIG (08 §4.3). */
data class ModuleConfig(
    val sensitivity: Sensitivity = Sensitivity.MEDIUM,
    val buzzer: Boolean = true,
    val rear: Boolean = false,
)

enum class Sensitivity { LOW, MEDIUM, HIGH }

/** COMMAND (08 §4.4). */
enum class ModuleCommand(val code: Int) { TEST(1), LEARN_ON(2), LEARN_OFF(3), REBOOT(4) }

/** One learning-mode packet (08 §4.5): pulse intervals in µs. */
data class RawPacket(val sensor: LaserSensor, val uptimeMs: Long, val ipiUs: List<Int>)

/** Byte layouts of 08 §4; little-endian. Decoders return null for anything malformed. */
object LaserProtocol {
    private const val VERSION = 1
    private const val EVENT_SIZE = 12
    private const val STATUS_SIZE = 8
    private const val CONFIG_SIZE = 4
    private const val RAW_HEADER = 8
    private const val FLAG_ARMED = 0x01
    private const val FLAG_LEARNING = 0x02
    private const val FLAG_OTA = 0x04

    /** EVENT `kind` codes, by position: 1 laser, 2 radar, 3 noise, 4 test. */
    private val KINDS = listOf(null, SignalKind.LASER, SignalKind.RADAR, SignalKind.NOISE, SignalKind.TEST)
    private val SENSORS = listOf(LaserSensor.FRONT, LaserSensor.REAR)

    fun event(bytes: ByteArray, nowMs: Long): ExternalSignal? {
        if (bytes.size < EVENT_SIZE) return null
        val buf = littleEndian(bytes)
        val version = buf.u8()
        val kind = KINDS.getOrNull(buf.u8())
        val sensor = SENSORS.getOrNull(buf.u8())
        val strength = buf.u8()
        val prfHz = buf.u16()
        val pulses = buf.u16()
        return if (version == VERSION && kind != null && sensor != null) {
            ExternalSignal(kind, sensor, prfHz, strength, pulses, nowMs)
        } else {
            null
        }
    }

    fun status(bytes: ByteArray): ModuleStatus? {
        if (bytes.size < STATUS_SIZE) return null
        val buf = littleEndian(bytes)
        val version = buf.u8()
        val flags = buf.u8()
        val status = ModuleStatus(
            armed = flags and FLAG_ARMED != 0,
            learning = flags and FLAG_LEARNING != 0,
            ota = flags and FLAG_OTA != 0,
            vinMv = buf.u16(),
            tempC = buf.get().toInt(),
            threshold = buf.u8(),
            firmware = FirmwareVersion.of(buf.u16()),
        )
        return status.takeIf { version == VERSION }
    }

    fun config(bytes: ByteArray): ModuleConfig? {
        if (bytes.size != CONFIG_SIZE) return null
        val buf = littleEndian(bytes)
        return Sensitivity.entries.getOrNull(buf.u8())?.let {
            ModuleConfig(it, buzzer = buf.u8() == 1, rear = buf.u8() == 1)
        }
    }

    fun encode(config: ModuleConfig): ByteArray = byteArrayOf(
        config.sensitivity.ordinal.toByte(),
        (if (config.buzzer) 1 else 0).toByte(),
        (if (config.rear) 1 else 0).toByte(),
        0,
    )

    fun encode(command: ModuleCommand): ByteArray = byteArrayOf(command.code.toByte())

    fun raw(bytes: ByteArray): RawPacket? {
        if (bytes.size < RAW_HEADER) return null
        val buf = littleEndian(bytes)
        val version = buf.u8()
        val count = buf.u8()
        val sensor = SENSORS.getOrNull(buf.u8())
        buf.get() // reserved
        val uptimeMs = buf.u32()
        val complete = bytes.size >= RAW_HEADER + Short.SIZE_BYTES * count
        return if (version == VERSION && sensor != null && complete) {
            RawPacket(sensor, uptimeMs, List(count) { buf.u16() })
        } else {
            null
        }
    }
}

internal fun littleEndian(bytes: ByteArray): ByteBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

internal fun littleEndian(size: Int): ByteBuffer = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

internal fun ByteBuffer.u8(): Int = java.lang.Byte.toUnsignedInt(get())

internal fun ByteBuffer.u16(): Int = java.lang.Short.toUnsignedInt(short)

internal fun ByteBuffer.u32(): Long = Integer.toUnsignedLong(int)
