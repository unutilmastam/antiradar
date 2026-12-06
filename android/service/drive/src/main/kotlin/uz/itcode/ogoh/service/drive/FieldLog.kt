package uz.itcode.ogoh.service.drive

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import timber.log.Timber
import uz.itcode.ogoh.core.model.AlertEvent
import uz.itcode.ogoh.core.model.Fix

/**
 * Field-test log (11 §5, "Sinov jurnali"): one CSV per drive in `files/fieldlog/`, only on the
 * device. Rows are queued and written on IO, so the alert pipeline never waits for the disk.
 */
@Singleton
class FieldLog @Inject constructor(@ApplicationContext private val context: Context) {
    private var lines: Channel<String>? = null
    private var lastFixMs = Long.MIN_VALUE

    val directory: File get() = File(context.filesDir, DIRECTORY)

    /** Logs, oldest first. */
    fun files(): List<File> = directory.listFiles { file -> file.name.endsWith(".csv") }.orEmpty().sortedBy { it.name }

    fun onFrame(scope: CoroutineScope, fix: Fix?, events: List<AlertEvent>, nowMs: Long) {
        val track = fix?.takeIf { it.timeMs - lastFixMs >= FIX_INTERVAL_MS }
        if (track == null && events.isEmpty()) return
        val out = lines ?: open(scope, nowMs)
        track?.let {
            lastFixMs = it.timeMs
            out.trySend(FieldLogFormat.fix(it))
        }
        events.forEach { out.trySend(FieldLogFormat.event(nowMs, fix, it)) }
    }

    fun onVote(scope: CoroutineScope, nowMs: Long, fix: Fix?, target: String, id: Int, yes: Boolean) {
        val out = lines ?: open(scope, nowMs)
        out.trySend(FieldLogFormat.vote(nowMs, fix, target, id, yes))
    }

    /** Ends the current file; the next row starts a new one. */
    fun close() {
        lines?.close()
        lines = null
        lastFixMs = Long.MIN_VALUE
    }

    private fun open(scope: CoroutineScope, nowMs: Long): Channel<String> {
        val channel = Channel<String>(CAPACITY, BufferOverflow.DROP_OLDEST)
        lines = channel
        val name = FieldLogFormat.fileName(nowMs)
        scope.launch(Dispatchers.IO) {
            runCatching {
                directory.mkdirs()
                files().dropLast(KEEP_FILES - 1).forEach { it.delete() }
                File(directory, name).bufferedWriter().use { writer ->
                    writer.appendLine(FieldLogFormat.HEADER)
                    for (line in channel) {
                        writer.appendLine(line)
                        // Flushed whenever the queue drains: a killed process loses at most a second.
                        if (channel.isEmpty) writer.flush()
                    }
                }
            }.onFailure { Timber.w(it, "Field log not written") }
        }
        return channel
    }

    private companion object {
        const val DIRECTORY = "fieldlog"
        const val FIX_INTERVAL_MS = 1_000L
        const val CAPACITY = 512
        const val KEEP_FILES = 30
    }
}
