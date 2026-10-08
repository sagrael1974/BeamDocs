package com.rafaelpaula.beamdocs.core.ui.callback

/*
 * Shared do-nothing callbacks for the default values of parameter classes.
 *
 * A lambda literal written as a default value (`= {}`) is a new instance on every
 * construction on a device, so two otherwise identical parameter objects are never
 * equal and Compose cannot skip the composable that takes them. These are single
 * instances; `ParameterClassDefaultLambdaTest` keeps data classes on them.
 */

private val NoOpAction: () -> Unit = {}
private val NoOpConsumer: (Any?) -> Unit = {}
private val NoOpBiConsumer: (Any?, Any?) -> Unit = { _, _ -> }

fun noOp(): () -> Unit = NoOpAction

// Parameters are erased at runtime, so one instance serves every type.
@Suppress("UNCHECKED_CAST")
fun <T> noOp1(): (T) -> Unit = NoOpConsumer as (T) -> Unit

@Suppress("UNCHECKED_CAST")
fun <A, B> noOp2(): (A, B) -> Unit = NoOpBiConsumer as (A, B) -> Unit
