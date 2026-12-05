package uz.itcode.ogoh.core.model

/**
 * Object types from docs/05-database.md (`cameras.type` and live `type`).
 * Names match the server enum strings exactly.
 */
enum class CameraType {
    SPEED_FIXED,
    AVG_START,
    AVG_END,
    RED_LIGHT,
    LANE,
    STOP_LINE,
    POLICE_POST,
    DUMMY,
    MOBILE_RADAR,
}
