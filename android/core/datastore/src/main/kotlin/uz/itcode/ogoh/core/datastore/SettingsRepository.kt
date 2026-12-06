package uz.itcode.ogoh.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext context: Context) {
    private val store = context.settingsStore

    val settings: Flow<AppSettings> = store.data.map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setOnboardingDone(done: Boolean) = store.setFlag(Keys.ONBOARDING_DONE, done)

    suspend fun setAutostart(enabled: Boolean) = store.setFlag(Keys.AUTOSTART, enabled)

    suspend fun setTelemetry(enabled: Boolean) = store.setFlag(Keys.TELEMETRY, enabled)

    suspend fun setOverlay(enabled: Boolean) = store.setFlag(Keys.OVERLAY, enabled)

    suspend fun setVerifyPrompts(enabled: Boolean) = store.setFlag(Keys.VERIFY_PROMPTS, enabled)

    suspend fun setFieldLog(enabled: Boolean) = store.setFlag(Keys.FIELD_LOG, enabled)

    suspend fun overlayPosition(landscape: Boolean): OverlayPosition {
        val prefs = store.data.first()
        val side = if (landscape) Keys.OVERLAY_LAND_RIGHT else Keys.OVERLAY_PORT_RIGHT
        val top = if (landscape) Keys.OVERLAY_LAND_TOP else Keys.OVERLAY_PORT_TOP
        val defaults = OverlayPosition()
        return OverlayPosition(prefs[side] ?: defaults.rightEdge, prefs[top] ?: defaults.topFraction)
    }

    suspend fun setOverlayPosition(landscape: Boolean, position: OverlayPosition) {
        store.edit {
            it[if (landscape) Keys.OVERLAY_LAND_RIGHT else Keys.OVERLAY_PORT_RIGHT] = position.rightEdge
            it[if (landscape) Keys.OVERLAY_LAND_TOP else Keys.OVERLAY_PORT_TOP] = position.topFraction
        }
    }

    suspend fun setMap3d(value: Map3dSetting) {
        store.edit { it[Keys.MAP_3D] = value.name }
    }
}

private suspend fun DataStore<Preferences>.setFlag(key: Preferences.Key<Boolean>, value: Boolean) {
    edit { it[key] = value }
}

private object Keys {
    val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    val AUTOSTART = booleanPreferencesKey("autostart")
    val TELEMETRY = booleanPreferencesKey("telemetry")
    val MAP_3D = stringPreferencesKey("map_3d")
    val OVERLAY = booleanPreferencesKey("overlay")
    val VERIFY_PROMPTS = booleanPreferencesKey("verify_prompts")
    val FIELD_LOG = booleanPreferencesKey("field_log")
    val OVERLAY_LAND_RIGHT = booleanPreferencesKey("overlay_land_right")
    val OVERLAY_LAND_TOP = floatPreferencesKey("overlay_land_top")
    val OVERLAY_PORT_RIGHT = booleanPreferencesKey("overlay_port_right")
    val OVERLAY_PORT_TOP = floatPreferencesKey("overlay_port_top")
}

private fun Preferences.toSettings(): AppSettings {
    val defaults = AppSettings()
    return AppSettings(
        onboardingDone = this[Keys.ONBOARDING_DONE] ?: defaults.onboardingDone,
        autostart = this[Keys.AUTOSTART] ?: defaults.autostart,
        telemetry = this[Keys.TELEMETRY] ?: defaults.telemetry,
        overlay = this[Keys.OVERLAY] ?: defaults.overlay,
        verifyPrompts = this[Keys.VERIFY_PROMPTS] ?: defaults.verifyPrompts,
        fieldLog = this[Keys.FIELD_LOG] ?: defaults.fieldLog,
        map3d = Map3dSetting.entries.firstOrNull { it.name == this[Keys.MAP_3D] } ?: defaults.map3d,
    )
}
