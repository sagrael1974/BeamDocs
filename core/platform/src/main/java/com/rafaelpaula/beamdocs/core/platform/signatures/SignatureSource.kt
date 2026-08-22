package com.rafaelpaula.beamdocs.core.platform.signatures

import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature

/**
 * A raw input the user picked to build a signature from. Decoupling "where the
 * pixels come from" from "where they are stored" lets the same source be written
 * either as the saved default or as a one-off transient (S4). [Drawn] (S4a) plugs in
 * here without touching the storage contract — exactly the payoff S4's abstraction
 * was introduced for.
 */
sealed interface SignatureSource {
    data class Image(val uri: OperationalUri) : SignatureSource
    data class Pdf(val uri: OperationalUri) : SignatureSource
    data class Drawn(val signature: DrawnSignature) : SignatureSource
}
