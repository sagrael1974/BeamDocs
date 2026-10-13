package com.rafaelpaula.beamdocs.navigation

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.rafaelpaula.beamdocs.core.navigation.Routes
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Navigates to the document behind a tapped reminder notification, once the shell can carry it.
 *
 * The request is held rather than dropped in every other state: App Lock, the welcome flow and an
 * unfinished scan all end eventually, and navigating out of them would either bypass the lock or
 * throw away an unsaved capture.
 */
@Composable
internal fun ReminderDeepLinkEffect(
    startupState: StartupState,
    documentAcquisitionInProgress: Boolean,
    navController: NavHostController
) {
    val context = LocalContext.current
    val requests = remember(context) { context.reminderDeepLinkRequests() }
    val pending by requests.pending.collectAsStateWithLifecycle()
    val request = pending
    LaunchedEffect(request, startupState, documentAcquisitionInProgress) {
        if (request == null) return@LaunchedEffect
        if (!shouldConsumeReminderDeepLink(startupState, documentAcquisitionInProgress)) {
            return@LaunchedEffect
        }
        // Consumed by token, so a tap that landed while this effect was starting survives.
        requests.consumeIfMatches(request.token)
        navController.navigate(Routes.documentDetail(request.documentId)) {
            // Entering from a notification should leave the documents list behind, whatever the
            // user happened to be looking at.
            popUpTo(Routes.DOCUMENTS) { inclusive = false }
            launchSingleTop = true
        }
    }
}

/** Whether a tapped reminder still waits for its navigation; the start-up splash holds for it. */
@Composable
internal fun rememberReminderDeepLinkPending(): Boolean {
    val context = LocalContext.current
    val requests = remember(context) { context.reminderDeepLinkRequests() }
    val pending by requests.pending.collectAsStateWithLifecycle()
    return pending != null
}

/**
 * The rule itself, kept free of Compose and the platform so it can be asserted directly.
 */
internal fun shouldConsumeReminderDeepLink(
    startupState: StartupState,
    documentAcquisitionInProgress: Boolean
): Boolean = startupState == StartupState.Documents && !documentAcquisitionInProgress

private fun Context.reminderDeepLinkRequests(): ReminderDeepLinkRequests =
    EntryPointAccessors
        .fromApplication(this, ReminderDeepLinkEntryPoint::class.java)
        .reminderDeepLinkRequests()

@EntryPoint
@InstallIn(SingletonComponent::class)
private interface ReminderDeepLinkEntryPoint {
    fun reminderDeepLinkRequests(): ReminderDeepLinkRequests
}
