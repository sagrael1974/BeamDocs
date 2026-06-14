package com.rafaelpaula.beamdocs.signatures.domain.model

data class SignaturePlacement(
    val pageIndex: Int = 0,
    val xPercent: Float,
    val yPercent: Float,
    val widthPercent: Float
)
