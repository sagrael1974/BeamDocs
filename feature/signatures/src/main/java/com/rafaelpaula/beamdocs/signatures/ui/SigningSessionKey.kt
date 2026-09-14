package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import java.util.UUID

/**
 * Identifies one signing session for [SignDocumentViewModel.load].
 *
 * The key is saved with the instance state, so an activity recreated by rotation
 * composes the session again under the same key and the ViewModel keeps the
 * signature on the page. Leaving signing takes the session out of composition and
 * discards the key: signing again gets a new one and a clean slate, without the
 * one-off signature. Both signing hosts take their key from here.
 */
@Composable
internal fun rememberSigningSessionKey(): String = rememberSaveable { UUID.randomUUID().toString() }
