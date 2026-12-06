package uz.itcode.ogoh

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import uz.itcode.ogoh.core.model.AppRelease
import uz.itcode.ogoh.core.network.ApiException
import uz.itcode.ogoh.core.network.OgohApi

/** Where the self-update is (01 §2.6: head units without Play). */
sealed interface UpdateState {
    data object Unknown : UpdateState

    data object Current : UpdateState

    data class Available(val release: AppRelease) : UpdateState

    data class Downloading(val release: AppRelease, val progress: Float) : UpdateState

    /** Handed to the system installer; the driver confirms there. */
    data object Installing : UpdateState

    data class Failed(val release: AppRelease?) : UpdateState
}

/**
 * Self-update (04 §3.8): asks the server for the newest APK, downloads it, checks its SHA-256
 * and gives it to [PackageInstaller]. The signature check is Android's: an APK signed with
 * another key cannot replace the app.
 */
@Singleton
class AppUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: OgohApi,
    private val client: OkHttpClient,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Unknown)
    private var pending: AppRelease? = null
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    suspend fun check() {
        if (_state.value is UpdateState.Downloading || _state.value == UpdateState.Installing) return
        _state.value = try {
            val release = api.latestApp()
            if (release != null && release.isNewerThan(BuildConfig.VERSION_CODE)) {
                UpdateState.Available(release)
            } else {
                UpdateState.Current
            }
        } catch (e: IOException) {
            Timber.i(e, "Update: offline")
            UpdateState.Unknown
        } catch (e: ApiException) {
            Timber.w(e, "Update: server error")
            UpdateState.Unknown
        }
    }

    suspend fun install(release: AppRelease) {
        if (_state.value is UpdateState.Downloading) return
        pending = release
        _state.value = UpdateState.Downloading(release, 0f)
        val file = File(context.cacheDir, "update.apk")
        val ok = try {
            download(release, file)
        } catch (e: IOException) {
            Timber.w(e, "Update: download failed")
            false
        }
        _state.value = if (ok && commit(file)) UpdateState.Installing else UpdateState.Failed(release)
        if (!ok) file.delete()
    }

    /** From [UpdateInstallReceiver]: the installer finished without installing. */
    fun onInstallFailed() {
        _state.value = UpdateState.Failed(pending)
    }

    /** Streams the APK to [file] while hashing it; false when the hash does not match. */
    private suspend fun download(release: AppRelease, file: File): Boolean = withContext(Dispatchers.IO) {
        val digest = MessageDigest.getInstance("SHA-256")
        client.newCall(Request.Builder().url(release.url).build()).execute().use { response ->
            val body = response.body
            if (!response.isSuccessful || body == null) throw IOException("HTTP ${response.code}")
            val total = body.contentLength().takeIf { it > 0 }
            var done = 0L
            body.byteStream().use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        done += read
                        total?.let { _state.value = UpdateState.Downloading(release, done.toFloat() / it) }
                    }
                }
            }
        }
        val hex = digest.digest().joinToString("") { "%02x".format(it) }
        (hex == release.sha256).also { if (!it) Timber.w("Update: SHA-256 mismatch") }
    }

    private suspend fun commit(file: File): Boolean = withContext(Dispatchers.IO) {
        try {
            val installer = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val id = installer.createSession(params)
            installer.openSession(id).use { session ->
                session.openWrite("ogoh.apk", 0, file.length()).use { out ->
                    file.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                session.commit(statusReceiver().intentSender)
            }
            true
        } catch (e: IOException) {
            Timber.w(e, "Update: installer session failed")
            false
        } catch (e: SecurityException) {
            Timber.w(e, "Update: installer refused")
            false
        }
    }

    private fun statusReceiver(): PendingIntent {
        // The installer adds the status and the confirmation intent: the PendingIntent must be mutable.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val intent = Intent(context, UpdateInstallReceiver::class.java).setPackage(context.packageName)
        return PendingIntent.getBroadcast(context, 0, intent, flags)
    }

    private companion object {
        const val BUFFER = 64 * 1024
    }
}
