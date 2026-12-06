package uz.itcode.ogoh.core.model

/** The newest APK on the server (04 §3.8), for head units without Play. */
data class AppRelease(
    val versionCode: Int,
    val versionName: String,
    val url: String,
    /** Lower-case hex SHA-256 of the APK. */
    val sha256: String,
    val notesUz: String,
    val notesRu: String,
) {
    fun isNewerThan(installedCode: Int): Boolean = versionCode > installedCode
}
