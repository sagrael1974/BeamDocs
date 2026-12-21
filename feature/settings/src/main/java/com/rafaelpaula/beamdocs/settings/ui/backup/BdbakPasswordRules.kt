package com.rafaelpaula.beamdocs.settings.ui.backup

/**
 * The one owner of the archive password rule. The password dialogs ask it and hold no rule and
 * no length of their own.
 *
 * A mistyped create password produces an archive nobody can ever open, and the mistake only
 * surfaces after a reinstall, so creating needs the password twice. Restoring has no such trap.
 */
internal object BdbakPasswordRules {

    private const val MIN_LENGTH = 8

    /** Creating needs at least [MIN_LENGTH] characters, typed the same way in both fields. */
    fun canCreate(password: CharSequence, confirmation: CharSequence): Boolean =
        password.length >= MIN_LENGTH && confirmation.contentEquals(password)

    /** Restoring needs at least [MIN_LENGTH] characters; there is no second field. */
    fun canRestore(password: CharSequence): Boolean = password.length >= MIN_LENGTH

    /**
     * The mismatch is reported only once the user has typed into the second field, not while it
     * is still empty by definition.
     */
    fun showsMismatch(password: CharSequence, confirmation: CharSequence): Boolean =
        confirmation.isNotEmpty() && !confirmation.contentEquals(password)
}
