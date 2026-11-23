package com.rafaelpaula.beamdocs.backup.data

import java.io.File
import java.util.UUID

/** A stager writing straight into [directory] under a fresh run id, for tests that stage without a registry. */
internal fun stagerFor(directory: File): BdbakRestoreStager =
    BdbakRestoreStager(RestoreStagingRun(UUID.randomUUID().toString(), directory, File::writeBytes))
