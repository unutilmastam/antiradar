package uz.itcode.ogoh.feature.drive

import kotlin.math.roundToInt
import uz.itcode.ogoh.core.designsystem.component.AlertLevel
import uz.itcode.ogoh.core.designsystem.component.UpcomingItem
import uz.itcode.ogoh.core.designsystem.theme.OgohTone
import uz.itcode.ogoh.core.model.ActiveAlert
import uz.itcode.ogoh.core.model.AlertStage
import uz.itcode.ogoh.core.model.AverageSpeedState
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.DriveState
import uz.itcode.ogoh.core.model.GpsStatus
import uz.itcode.ogoh.core.model.LaserSensor
import uz.itcode.ogoh.core.model.ModuleLink
import uz.itcode.ogoh.core.model.VerifyRequest

/** What the drive screen shows; built from [DriveState] by [DriveUi.from] (pure, tested). */
data class DriveUi(
    val speedKmh: Int?,
    val speedOver: Boolean,
    val gpsTone: OgohTone,
    val satellites: Int?,
    val muted: Boolean,
    val barLevel: AlertLevel?,
    val content: DriveContent,
    val upcoming: List<UpcomingItem>,
    val simulation: Boolean,
    /** "Xabar berish" needs a position to report (07 §5). */
    val canReport: Boolean = false,
    /** Open verification prompt (07 §6). */
    val verify: VerifyRequest? = null,
    /** Status strip item; null hides it (no module paired). */
    val moduleConnected: Boolean? = null,
) {
    companion object {
        private const val UPCOMING = 2
        private val AVERAGE_TYPES = setOf(CameraType.AVG_START, CameraType.AVG_END)
        private val NO_GPS = setOf(GpsStatus.SEARCHING, GpsStatus.WEAK, GpsStatus.LOST)

        fun from(state: DriveState): DriveUi {
            val location = state.location
            val noGps = location.status in NO_GPS
            val primary = state.alerts.firstOrNull()
            val average = state.average?.takeIf { primary == null || primary.type in AVERAGE_TYPES }
            val laser = state.laser
            val content = when {
                laser != null -> DriveContent.Laser(rear = laser.sensor == LaserSensor.REAR)
                average != null -> average.toContent()
                primary != null -> primary.toContent()
                noGps -> DriveContent.NoGps
                state.cameraCount == 0 -> DriveContent.NoDatabase
                else -> DriveContent.Idle(state.cameraCount)
            }
            return DriveUi(
                speedKmh = if (noGps) null else location.fix?.speedKmh?.roundToInt(),
                speedOver = content.isOver,
                gpsTone = if (location.status == GpsStatus.OK) OgohTone.Ok else OgohTone.Caution,
                satellites = location.satellitesUsed,
                muted = state.muted,
                barLevel = content.barLevel,
                content = content,
                upcoming = state.alerts.drop(1).filter { it.stage != AlertStage.PASSED }.take(UPCOMING).map {
                    UpcomingItem(it.cameraId.toLong(), it.type, it.distanceM.roundToInt(), it.speedLimit, it.isLive)
                },
                simulation = state.simulation,
                canReport = location.fix != null && !noGps,
                verify = state.verify,
                moduleConnected = when (state.module) {
                    ModuleLink.NONE -> null
                    ModuleLink.CONNECTED -> true
                    ModuleLink.CONNECTING, ModuleLink.DISCONNECTED -> false
                },
            )
        }

        private fun ActiveAlert.toContent() = DriveContent.Alert(
            type = type,
            distanceMeters = distanceM.roundToInt().coerceAtLeast(0),
            speedLimit = speedLimit,
            progress = progress,
            level = when {
                stage == AlertStage.PASSED -> AlertLevel.Passed
                over -> AlertLevel.Over
                stage == AlertStage.NEAR -> AlertLevel.Near
                else -> AlertLevel.Approach
            },
            live = isLive,
            groupSize = groupSize,
        )

        private fun AverageSpeedState.toContent() = DriveContent.Average(
            speedLimit = speedLimit,
            averageKmh = averageKmh?.roundToInt(),
            remainingMeters = remainingM.roundToInt(),
            allowedKmh = allowedKmh?.roundToInt(),
            progress = progress,
            over = exceeded || (averageKmh ?: 0.0) > speedLimit,
        )

        private val ActiveAlert.isLive: Boolean get() = type == CameraType.MOBILE_RADAR
    }
}

/** The right column (head unit) or the block under the speed (phone), 07 §1.3–1.5 and §2. */
sealed interface DriveContent {
    val barLevel: AlertLevel? get() = null
    val isOver: Boolean get() = false

    data class Alert(
        val type: CameraType,
        val distanceMeters: Int,
        val speedLimit: Int?,
        val progress: Float,
        val level: AlertLevel,
        val live: Boolean,
        val groupSize: Int,
    ) : DriveContent {
        override val barLevel: AlertLevel? get() = level.takeIf { it != AlertLevel.Passed }
        override val isOver: Boolean get() = level == AlertLevel.Over
    }

    data class Average(
        val speedLimit: Int,
        val averageKmh: Int?,
        val remainingMeters: Int,
        val allowedKmh: Int?,
        val progress: Float,
        val over: Boolean,
    ) : DriveContent {
        override val barLevel: AlertLevel get() = if (over) AlertLevel.Over else AlertLevel.Approach
        override val isOver: Boolean get() = over
    }

    /** Laser alert (07 §3): above every camera card while it lasts. */
    data class Laser(val rear: Boolean) : DriveContent {
        override val barLevel: AlertLevel get() = AlertLevel.Laser
    }

    data class Idle(val cameraCount: Int) : DriveContent

    data object NoGps : DriveContent

    data object NoDatabase : DriveContent
}
