package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Process-local handover between the password dialog and [EncryptedBackupWorker].
 *
 * Neither the password nor the backup folder URI may be persisted: `WorkRequest` input `Data` is
 * written to WorkManager's database, and a SAF tree URI is exactly the kind of path this project
 * keeps out of durable storage and logs. So the request lives only here, in memory, keyed by work
 * id — the id is the only thing that travels through `Data`.
 *
 * The consequences are deliberate and bounded:
 * - the backup continues while the process lives, including after the user leaves Settings;
 * - after process death this map is empty by construction, so the worker fails without retrying;
 * - the partial `.part` file is left behind and the user starts the backup again.
 */
@Singleton
class EncryptedBackupRequestRegistry @Inject constructor() {
    private val lock = Any()
    private val requests = mutableMapOf<UUID, EncryptedBackupRequest>()

    fun register(workId: UUID, request: EncryptedBackupRequest) {
        synchronized(lock) { requests[workId] = request }
    }

    /** Hands the request to the worker exactly once; a second read finds nothing. */
    fun take(workId: UUID): EncryptedBackupRequest? =
        synchronized(lock) { requests.remove(workId) }

    fun discard(workId: UUID) {
        synchronized(lock) { requests.remove(workId) }?.password?.close()
    }
}

/** [includeSavedSignature] is this run's opt-in (BK2c); like the password it lives only in memory. */
class EncryptedBackupRequest(
    val treeUri: OperationalUri,
    val password: WipeablePassword,
    val includeSavedSignature: Boolean
)
