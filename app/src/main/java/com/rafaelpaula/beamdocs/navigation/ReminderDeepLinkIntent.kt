package com.rafaelpaula.beamdocs.navigation

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.rafaelpaula.beamdocs.MainActivity

/**
 * The intent contract between the reminder notification and [MainActivity].
 *
 * It is deliberately not a deep link: the intent is explicit, no `<intent-filter>` declares it and
 * nothing outside the app is expected to build one. The [data] URI only exists to keep the pending
 * intents of two reminders distinct - `PendingIntent` compares action and data and ignores extras,
 * so without it the second reminder would reuse the first one's target.
 *
 * The URI carries the notification id, which is already a hash of the reminder id rather than the
 * id itself, because the platform surfaces intent data in system logs.
 */
internal object ReminderDeepLinkIntent {

    const val ACTION_OPEN_REMINDER = "com.rafaelpaula.beamdocs.action.OPEN_REMINDER"
    private const val EXTRA_DOCUMENT_ID = "com.rafaelpaula.beamdocs.extra.DOCUMENT_ID"
    private const val SCHEME = "beamdocs-reminder"
    private const val NO_DOCUMENT_ID = -1L

    fun pendingIntent(
        context: Context,
        documentId: Long,
        notificationId: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN_REMINDER)
            .setData(Uri.parse("$SCHEME://open/$notificationId"))
            .putExtra(EXTRA_DOCUMENT_ID, documentId)
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        return PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun readDocumentId(intent: Intent?): Long? = resolveDocumentId(
        action = intent?.action,
        rawDocumentId = intent?.getLongExtra(EXTRA_DOCUMENT_ID, NO_DOCUMENT_ID) ?: NO_DOCUMENT_ID
    )

    /**
     * Split out from [readDocumentId] so the rule itself is reachable without a platform `Intent`.
     */
    fun resolveDocumentId(action: String?, rawDocumentId: Long): Long? = when {
        action != ACTION_OPEN_REMINDER -> null
        rawDocumentId <= 0L -> null
        else -> rawDocumentId
    }
}
