package com.clevercorner.relic.data.save

import androidx.datastore.core.CorruptionException
import com.clevercorner.relic.crash.CrashReporter
import com.clevercorner.relic.log.AppLog
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/** What a corrupt save cost the player, once the dust settled. */
enum class SaveRecoveryOutcome {
    /** The mirror was readable. Progress is back to the last mirrored moment. */
    RESTORED_FROM_MIRROR,

    /** Neither the save nor the mirror could be read. The player starts over. */
    RESET,
}

/**
 * The safety net under the save file.
 *
 * ## Why this exists
 *
 * `DataStore` writes atomically, so the file is never half-written -- but
 * "atomic" is not "indestructible". A disk error, a filesystem that lied
 * about an fsync, a restore of a backup written by a future version, or a
 * plain bug in a `@Serializable` class all produce the same thing: bytes on
 * disk that this build cannot parse.
 *
 * The old behaviour was to quietly return an empty save. The player lost
 * every restored plot, their coins, their streak and their ad-free
 * entitlement, was told nothing, and the empty save overwrote the unreadable
 * one on the next tap -- so there was not even anything left to look at.
 *
 * ## The policy
 *
 * 1. **Quarantine.** The unreadable bytes are moved aside to [quarantineFile]
 *    before anything else touches them. They cost a few KB and they are the
 *    only evidence of what went wrong.
 * 2. **Try the mirror.** [mirror] keeps a second copy of the last known-good
 *    save. If it parses, that is the answer, and the player loses at most the
 *    work since the last mirror rather than all of it.
 * 3. **Report.** A non-fatal goes to Crashlytics either way, with which path
 *    was taken. Silent data loss is invisible data loss.
 * 4. **Tell the player.** [outcome] is observable so the UI can say "we could
 *    not read your progress" instead of pretending they are new here.
 *
 * Every step is best-effort: a failure inside the safety net must never be
 * worse than the problem it is catching, so the recovery path can always
 * fall through to a default save.
 */
class SaveRecovery(
    private val saveFile: File,
    private val crashReporter: CrashReporter,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) {

    /** The last known-good save, written by [mirror]. Never read by DataStore directly. */
    val mirrorFile: File = File(saveFile.parentFile, "${saveFile.name}.bak")

    /** Where unreadable bytes go to be looked at later. One slot: the newest failure wins. */
    private val quarantineFile: File = File(saveFile.parentFile, "${saveFile.name}.corrupt")

    private val _outcome = MutableStateFlow<SaveRecoveryOutcome?>(null)

    /** Null until something has actually gone wrong. Set at most once per process. */
    val outcome: StateFlow<SaveRecoveryOutcome?> = _outcome.asStateFlow()

    /** The player has read the notice; stop showing it. */
    fun acknowledge() {
        _outcome.value = null
    }

    /**
     * DataStore's last resort: whatever this returns becomes the new save
     * file, so it must return something sane and must not throw.
     */
    fun recover(cause: CorruptionException): GameSaveDto {
        quarantine()
        val restored = readMirror()
        _outcome.value =
            if (restored != null) SaveRecoveryOutcome.RESTORED_FROM_MIRROR else SaveRecoveryOutcome.RESET
        report(cause, _outcome.value)
        return restored ?: GameSaveDto()
    }

    /**
     * Copies [save] over the mirror, atomically.
     *
     * Called on a throttle rather than on every write: the mirror exists to
     * bound a disaster, not to be a second live save, and doubling the app's
     * write volume to protect against a once-in-a-million read failure would
     * be a poor trade.
     */
    suspend fun mirror(save: GameSaveDto): Unit = withContext(io) {
        runCatching {
            val staging = File(mirrorFile.parentFile, "${mirrorFile.name}.tmp")
            staging.writeBytes(encodeSave(save))
            // Rename over the old mirror. A crash mid-write leaves the
            // previous mirror intact, which is the entire point of staging.
            if (!staging.renameTo(mirrorFile)) {
                staging.copyTo(mirrorFile, overwrite = true)
                staging.delete()
            }
        }.onFailure { error ->
            // A mirror that cannot be written is a weaker safety net, not a
            // broken game. Report it and carry on.
            AppLog.w(TAG, error) { "Could not mirror the save" }
            crashReporter.recordException(MirrorFailed(error))
        }
    }

    private fun quarantine() {
        runCatching {
            if (!saveFile.exists()) return@runCatching
            saveFile.copyTo(quarantineFile, overwrite = true)
            crashReporter.setKey(KEY_QUARANTINE_BYTES, quarantineFile.length().toString())
        }.onFailure { error ->
            AppLog.w(TAG, error) { "Could not quarantine the unreadable save" }
        }
    }

    private fun readMirror(): GameSaveDto? = runCatching {
        if (!mirrorFile.exists()) null else decodeSave(mirrorFile.readBytes())
    }.getOrNull()

    private fun report(cause: CorruptionException, outcome: SaveRecoveryOutcome?) {
        AppLog.w(TAG, cause) { "Save unreadable; outcome=$outcome" }
        crashReporter.setKey(KEY_OUTCOME, outcome?.name ?: "UNKNOWN")
        crashReporter.recordException(SaveCorrupted(outcome, cause))
    }

    private companion object {
        const val TAG = "SaveRecovery"
        const val KEY_OUTCOME = "save_recovery_outcome"
        const val KEY_QUARANTINE_BYTES = "save_quarantine_bytes"
    }
}

/**
 * Distinct exception types, because these arrive as non-fatals and
 * Crashlytics groups by type and top frame. A corrupt save and a failed
 * mirror are different problems and should not share an issue.
 */
class SaveCorrupted(outcome: SaveRecoveryOutcome?, cause: Throwable) :
    Exception("Save file unreadable, recovery outcome: ${outcome?.name ?: "UNKNOWN"}", cause)

class MirrorFailed(cause: Throwable) : Exception("Could not write the save mirror", cause)
