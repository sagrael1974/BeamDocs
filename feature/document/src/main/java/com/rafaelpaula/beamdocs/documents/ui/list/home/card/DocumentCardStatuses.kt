package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderDueWording
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import com.rafaelpaula.beamdocs.documents.ui.reminders.reminderDueWording

/** A card's statuses in reading order. */
internal enum class DocumentCardStatus {
    Favorite,
    Deadline,
    SignedCopy
}

/**
 * The favorite star comes first, then the deadline, then the signed copy. An empty list means the
 * card has no status region.
 */
internal fun documentCardStatuses(
    isFavorite: Boolean,
    hasDeadline: Boolean,
    isSignedCopy: Boolean
): List<DocumentCardStatus> =
    buildList {
        if (isFavorite) add(DocumentCardStatus.Favorite)
        if (hasDeadline) add(DocumentCardStatus.Deadline)
        if (isSignedCopy) add(DocumentCardStatus.SignedCopy)
    }

/**
 * The status region under a card's folder line, in the text column. It wraps within that column when
 * its marks do not fit and is absent when there is nothing to show. A mark is an icon and coloured
 * text with no pill behind it, like Luma's clock and amber time (2026-10-01): no border, shadow,
 * container or button role.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DocumentCardStatusRegion(
    reminder: DocumentReminderUiModel?,
    isSignedCopy: Boolean,
    isFavorite: Boolean,
    modifier: Modifier = Modifier
) {
    val statuses = documentCardStatuses(
        isFavorite = isFavorite,
        hasDeadline = reminder != null,
        isSignedCopy = isSignedCopy
    )
    if (statuses.isEmpty()) return
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = BeamUi.space8),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        statuses.forEach { status ->
            when (status) {
                DocumentCardStatus.Favorite -> DocumentFavoriteStar()
                DocumentCardStatus.Deadline -> reminder?.let { DocumentDeadlineMark(reminder = it) }
                DocumentCardStatus.SignedCopy -> DocumentSignedCopyMark()
            }
        }
    }
}

/**
 * The due date of one document. A future or today's date reads in amber: today and tomorrow in
 * words, like Start's reminder bar ([reminderDueWording]), later dates as the compact date; overdue
 * keeps the overdue colour and names the state in words. A screen reader hears the state and the
 * full date once: the mark carries the description and its visible text is hidden from
 * accessibility, while staying in the semantics tree for tests.
 */
@Composable
private fun DocumentDeadlineMark(reminder: DocumentReminderUiModel) {
    val palette = BeamColors.current
    val style = BeamType.documentCardStatus
    if (reminder.status != ReminderStatus.OVERDUE) {
        DocumentStatusMark(
            contentColor = palette.badgeDeadlineContent,
            description = reminder.formattedDueDate
        ) {
            StatusIcon(imageVector = BeamIcons.Reminder)
            Text(
                text = when (reminderDueWording(reminder.status)) {
                    ReminderDueWording.Today -> stringResource(R.string.reminder_status_today)
                    ReminderDueWording.Tomorrow -> stringResource(R.string.reminder_status_tomorrow)
                    ReminderDueWording.Overdue,
                    ReminderDueWording.OnDate -> reminder.compactDueDate
                },
                modifier = SpokenByTheMark,
                style = style,
                maxLines = 1,
                softWrap = false
            )
        }
        return
    }
    val statusLabel = stringResource(R.string.reminder_status_overdue)
    DocumentStatusMark(
        contentColor = palette.overdueContent,
        description = "$statusLabel, ${reminder.formattedDueDate}"
    ) {
        StatusIcon(imageVector = BeamIcons.Reminder)
        StatusLabelAndValue(label = statusLabel, value = reminder.compactDueDate, style = style)
    }
}

/**
 * The favorite star, first among the marks. The
 * gold fill carries it on the dark card and the gold-brown outline on the light one.
 */
@Composable
private fun DocumentFavoriteStar() {
    val palette = BeamColors.current
    val description = stringResource(R.string.favorites)
    Box(
        modifier = Modifier
            .size(BeamUi.iconMd)
            .semantics { contentDescription = description }
    ) {
        Icon(imageVector = BeamIcons.FavoriteFilled, contentDescription = null, tint = palette.favoriteStarFill)
        Icon(imageVector = BeamIcons.Favorite, contentDescription = null, tint = palette.favoriteStarOutline)
    }
}

/**
 * An existing signed copy: the signature icon and words in `textSub`. It says nothing about verifying
 * an electronic signature.
 */
@Composable
private fun DocumentSignedCopyMark() {
    DocumentStatusMark(contentColor = BeamColors.current.textSub, description = null) {
        StatusIcon(imageVector = BeamIcons.Signature)
        Text(text = stringResource(R.string.document_card_signed_copy), style = BeamType.documentCardStatus)
    }
}

/**
 * One status: icon and text in [contentColor], straight on the card. The minimum height stays from
 * the chip it replaced, so the card does not jump.
 */
@Composable
private fun DocumentStatusMark(
    contentColor: Color,
    description: String?,
    content: @Composable RowScope.() -> Unit
) {
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Row(
            modifier = Modifier
                .heightIn(min = BeamUi.documentMetadataItemMinHeight)
                .then(
                    if (description == null) {
                        Modifier
                    } else {
                        Modifier.semantics { contentDescription = description }
                    }
                ),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

/** The status icon takes the mark's colour from [LocalContentColor]. */
@Composable
private fun StatusIcon(imageVector: ImageVector) {
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        modifier = Modifier.size(BeamUi.documentChipIcon)
    )
    Spacer(Modifier.width(BeamUi.space4))
}

/**
 * A label and its value inside one mark, e.g. `Po terminie · 31.08`. Neither half may be lost to an
 * ellipsis - the label is the state, the value the date - so when the pair does not fit on one line
 * the value moves under the label.
 */
@Composable
private fun StatusLabelAndValue(label: String, value: String, style: TextStyle) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val singleLineText = label + DOCUMENT_META_SEPARATOR + value
    BoxWithConstraints {
        val staysOnOneLine = remember(singleLineText, style, density, constraints.maxWidth) {
            documentMetaFitsOneLine(
                measuredWidthPx = textMeasurer.measure(
                    text = AnnotatedString(singleLineText),
                    style = style,
                    maxLines = 1,
                    softWrap = false
                ).size.width,
                availableWidthPx = constraints.maxWidth
            )
        }
        if (staysOnOneLine) {
            Text(text = singleLineText, modifier = SpokenByTheMark, style = style, maxLines = 1, softWrap = false)
            return@BoxWithConstraints
        }
        Column {
            Text(text = label, modifier = SpokenByTheMark, style = style)
            Text(text = value, modifier = SpokenByTheMark, style = style)
        }
    }
}

/** Visible mark text whose meaning the mark already announces in its content description. */
private val SpokenByTheMark = Modifier.semantics { hideFromAccessibility() }
