package com.rafaelpaula.beamdocs.core.common

import kotlinx.coroutines.CoroutineDispatcher

data class CoroutineDispatchers(
    val main: CoroutineDispatcher,
    val io: CoroutineDispatcher,
    val default: CoroutineDispatcher,
    val renderer: CoroutineDispatcher = default
)
