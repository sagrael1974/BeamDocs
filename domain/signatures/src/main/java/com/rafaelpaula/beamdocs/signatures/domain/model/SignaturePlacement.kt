package com.rafaelpaula.beamdocs.signatures.domain.model

import java.io.Serializable

/**
 * Normalized (0..1) signature position on a specific page. [Serializable] so the
 * ViewModel can persist the per-page placement map through process death via
 * SavedStateHandle — the fields are just numbers.
 */
data class SignaturePlacement(
    val pageIndex: Int = 0,
    val xPercent: Float,
    val yPercent: Float,
    val widthPercent: Float
) : Serializable
