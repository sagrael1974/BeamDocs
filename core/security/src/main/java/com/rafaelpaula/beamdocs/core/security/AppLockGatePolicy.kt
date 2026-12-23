package com.rafaelpaula.beamdocs.core.security

/** What the lock gate offers while the app is locked. */
enum class AppLockGateMode {
    /** The device has a screen lock: the gate asks for it. */
    Unlock,

    /** The device has no screen lock, so nothing can confirm the user: the gate leads to setting one. */
    DeviceLockRequired
}

/** What an unlock tap led to, and so what the gate has to do next. */
enum class AppLockUnlockTap {
    /** The credential prompt is on its way; only its result may unlock. */
    PromptLaunched,

    /** The prompt did not start: it is no longer pending, the app stays locked, the user may retry. */
    PromptNotStarted,

    /** There is no credential to confirm: the gate changes to [AppLockGateMode.DeviceLockRequired]. */
    DeviceLockRequired
}

/**
 * The rules of the lock gate itself: which state it shows and what its button does. When the app is
 * locked is [BeamSecurityPolicy.shouldRequireUnlock]; nothing here unlocks.
 *
 * Starting an activity is a platform call, so the caller passes it in, together with
 * `isStartFailure`, which names the exceptions a failed start throws. Any other exception is a
 * defect and propagates.
 */
object AppLockGatePolicy {
    fun mode(deviceCredentialAvailable: Boolean): AppLockGateMode =
        if (deviceCredentialAvailable) AppLockGateMode.Unlock else AppLockGateMode.DeviceLockRequired

    /** [prompt] is null when the device has no credential to confirm; then nothing is launched. */
    fun <T : Any> unlockTap(
        prompt: T?,
        isStartFailure: (RuntimeException) -> Boolean,
        launchPrompt: (T) -> Unit
    ): AppLockUnlockTap = when {
        prompt == null -> AppLockUnlockTap.DeviceLockRequired
        starts(isStartFailure) { launchPrompt(prompt) } -> AppLockUnlockTap.PromptLaunched
        else -> AppLockUnlockTap.PromptNotStarted
    }

    /**
     * Tries the lock setup screens in order and stops at the first that starts. Returns whether one
     * did. Either way the gate keeps its state: only a later read of the device changes it.
     */
    fun <T> startLockSetup(
        candidates: List<T>,
        isStartFailure: (RuntimeException) -> Boolean,
        start: (T) -> Unit
    ): Boolean = candidates.any { candidate -> starts(isStartFailure) { start(candidate) } }

    private fun starts(isStartFailure: (RuntimeException) -> Boolean, start: () -> Unit): Boolean =
        try {
            start()
            true
        } catch (failure: RuntimeException) {
            if (!isStartFailure(failure)) throw failure
            false
        }
}
