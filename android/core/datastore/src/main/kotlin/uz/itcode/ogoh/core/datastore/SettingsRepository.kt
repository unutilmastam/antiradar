package uz.itcode.ogoh.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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

    suspend fun setOnboardingDone(done: Boolean) = set(Keys.ONBOARDING_DONE, done)

    suspend fun setAutostart(enabled: Boolean) = set(Keys.AUTOSTART, enabled)

    suspend fun setTelemetry(enabled: Boolean) = set(Keys.TELEMETRY, enabled)

    suspend fun setMap3d(value: Map3dSetting) {
        store.edit { it[Keys.MAP_3D] = value.name }
    }

    private suspend fun set(key: Preferences.Key<Boolean>, value: Boolean) {
        store.edit { it[key] = value }
    }

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val AUTOSTART = booleanPreferencesKey("autostart")
        val TELEMETRY = booleanPreferencesKey("telemetry")
        val MAP_3D = stringPreferencesKey("map_3d")
    }

    private fun Preferences.toSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            onboardingDone = this[Keys.ONBOARDING_DONE] ?: defaults.onboardingDone,
            autostart = this[Keys.AUTOSTART] ?: defaults.autostart,
            telemetry = this[Keys.TELEMETRY] ?: defaults.telemetry,
            map3d = Map3dSetting.entries.firstOrNull { it.name == this[Keys.MAP_3D] } ?: defaults.map3d,
        )
    }
}
