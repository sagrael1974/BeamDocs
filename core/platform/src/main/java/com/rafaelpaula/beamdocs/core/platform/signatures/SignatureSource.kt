package com.rafaelpaula.beamdocs.core.platform.signatures

import com.rafaelpaula.beamdocs.core.privacy.OperationalUri

/**
 * A raw input the user picked to build a signature from. Decoupling "where the
 * pixels come from" from "where they are stored" lets the same source be written
 * either as the saved default or as a one-off transient (S4). S4a adds a `Drawn`
 * variant here without touching the storage contract.
 */
sealed interface SignatureSource {
    data class Image(val uri: OperationalUri) : SignatureSource
    data class Pdf(val uri: OperationalUri) : SignatureSource
}
