package uz.itcode.ogoh.core.designsystem.component

import androidx.compose.runtime.Immutable
import uz.itcode.ogoh.core.model.CameraType

/** One object further ahead, below the main AlertCard (07 §1.1). */
@Immutable
data class UpcomingItem(
    val id: Long,
    val type: CameraType,
    val distanceMeters: Int,
    val speedLimitKmh: Int?,
    val live: Boolean = false,
)
