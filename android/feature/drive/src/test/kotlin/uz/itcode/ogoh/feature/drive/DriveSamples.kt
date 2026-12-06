package uz.itcode.ogoh.feature.drive

import uz.itcode.ogoh.core.model.ActiveAlert
import uz.itcode.ogoh.core.model.AlertStage
import uz.itcode.ogoh.core.model.AverageSpeedState
import uz.itcode.ogoh.core.model.CameraType
import uz.itcode.ogoh.core.model.DriveState
import uz.itcode.ogoh.core.model.Fix
import uz.itcode.ogoh.core.model.GeoPoint
import uz.itcode.ogoh.core.model.GpsStatus
import uz.itcode.ogoh.core.model.LocationState

/** Drive states used by the mapping and screenshot tests. */
internal object DriveSamples {
    private fun location(kmh: Double, status: GpsStatus = GpsStatus.OK) =
        LocationState(status, Fix(GeoPoint(41.31, 69.24), kmh / Fix.MPS_TO_KMH, 90.0, 5.0, 0), satellitesUsed = 12)

    private fun alert(
        id: Int,
        type: CameraType,
        distance: Double,
        limit: Int?,
        stage: AlertStage = AlertStage.APPROACH,
        over: Boolean = false,
        group: Int = 1,
    ) = ActiveAlert(id, type, distance, limit, stage, over, progress = 0.6f, groupSize = group)

    private val upcoming = listOf(
        alert(2, CameraType.MOBILE_RADAR, 1_200.0, 60),
        alert(3, CameraType.RED_LIGHT, 1_900.0, 70),
    )

    val idle = DriveState(location(64.0), cameraCount = 4_812, dataVersion = 18_204)
    val approach = idle.copy(
        location = location(66.0),
        alerts =
        listOf(alert(1, CameraType.SPEED_FIXED, 420.0, 70)) + upcoming,
    )
    val near = idle.copy(
        location = location(68.0),
        alerts = listOf(alert(1, CameraType.SPEED_FIXED, 140.0, 70, AlertStage.NEAR)),
    )
    val over = idle.copy(
        location = location(87.0),
        alerts = listOf(alert(1, CameraType.SPEED_FIXED, 380.0, 70, over = true)) + upcoming.take(1),
    )
    val passed = idle.copy(alerts = listOf(alert(1, CameraType.SPEED_FIXED, -35.0, 70, AlertStage.PASSED)))
    val group = idle.copy(
        alerts = listOf(
            alert(1, CameraType.RED_LIGHT, 380.0, 60, group = 2),
            alert(4, CameraType.LANE, 440.0, 60, group = 0),
        ),
    )
    val average = idle.copy(
        location = location(73.0),
        average = AverageSpeedState(1, 70, 68.4, 3_100.0, 74.2, exceeded = false, progress = 0.38f),
    )
    val noGps = idle.copy(location = LocationState(GpsStatus.LOST, null, satellitesUsed = 3))
    val noDatabase = DriveState(location(42.0), cameraCount = 0, muted = true)
    val simulation = approach.copy(simulation = true)

    val all = mapOf(
        "idle" to idle,
        "approach" to approach,
        "near" to near,
        "over" to over,
        "passed" to passed,
        "group" to group,
        "average" to average,
        "no_gps" to noGps,
        "no_database" to noDatabase,
        "simulation" to simulation,
    )
}
