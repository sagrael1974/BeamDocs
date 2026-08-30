package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette

/**
 * The document as the library will show it: its name as a title, then folder and
 * due date as one metadata line. Deliberately not a form — three equally weighted
 * labelled rows, two of them empty states, read as an unfilled settings screen
 * and buried the one value Save actually requires.
 *
 * Only the name is edited in place; the two metadata segments hand over to the
 * folder picker and the reminder sheet.
 */
@Composable
internal fun PostScanReviewSummary(
    info: PostScanDocumentInfo,
    showSuggestionMarkers: Boolean,
    actions: PostScanDocumentInfoActions
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val policy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            PostScanReviewNameRow(
                name = info.name,
                onNameChange = actions.onNameChange,
                useLargeTextRows = policy.useLargeTextRows
            )
            PostScanReviewMetaRow(
                info = info,
                actions = actions,
                wrapSegments = policy.allowFunctionalTextWrap
            )
            PostScanReviewSuggestionMarker(
                info = info,
                showSuggestionMarkers = showSuggestionMarkers
            )
        }
    }
}

/**
 * The name carries the weight of a document title, not of a metadata value: it is
 * the only value Save requires, and Save is disabled while it is blank.
 */
@Composable
private fun PostScanReviewNameRow(
    name: String,
    onNameChange: (String) -> Unit,
    useLargeTextRows: Boolean
) {
    val palette = postScanPalette()
    val focusManager = LocalFocusManager.current
    // The label is gone from the screen but not from the accessibility tree: an
    // unlabelled title field would leave a screen reader with nothing but the
    // value. This is why `review_document_name_label` is still in use.
    val nameFieldDescription = stringResource(R.string.review_document_name_label)
    val rowMinHeight = if (useLargeTextRows) {
        BeamUi.largeTextRowMinHeight
    } else {
        BeamUi.minTouchTarget
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = rowMinHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        BasicTextField(
            value = name,
            onValueChange = onNameChange,
            singleLine = false,
            maxLines = 2,
            textStyle = BeamType.cardTitle.copy(color = palette.text),
            // Without this the return key inserts a newline into the document
            // name, and the save only trims the ends — an inner line break would
            // reach the database. Done dismisses the keyboard and nothing else:
            // it must never stand in for the Save button.
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            // The visible label is gone, so the field states its own purpose to a
            // screen reader.
            modifier = Modifier
                .weight(1f)
                .semantics {
                    contentDescription = nameFieldDescription
                },
            decorationBox = { innerTextField ->
                Box {
                    if (name.isBlank()) {
                        Text(
                            text = stringResource(R.string.rename_empty_error),
                            style = BeamType.cardTitle,
                            color = palette.danger,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
            }
        )
        // Without a label this icon is the only thing that says the title is
        // editable.
        Icon(
            imageVector = BeamIcons.Edit,
            contentDescription = null,
            tint = palette.primary,
            modifier = Modifier.size(BeamUi.iconSm)
        )
    }
}

/**
 * Folder and due date on one line, the way a document card shows its metadata.
 * Each segment is its own touch target: at [BeamType.cardMeta] the text alone is
 * roughly 20 dp tall, well under the minimum.
 */
@Composable
private fun PostScanReviewMetaRow(
    info: PostScanDocumentInfo,
    actions: PostScanDocumentInfoActions,
    wrapSegments: Boolean
) {
    val palette = postScanPalette()
    val folderValue = info.selectedFolderName
        ?: info.proposedFolderName
        ?: stringResource(R.string.no_folder)
    val folderIsEmpty = info.selectedFolderName == null && info.proposedFolderName == null
    val dueDateValue = info.dueDateValue ?: stringResource(R.string.post_scan_due_date_add)
    val folderLabel = stringResource(R.string.review_folder_label)
    val dueDateLabel = stringResource(R.string.reminder_due_date_label)

    if (wrapSegments) {
        // Same rule as DocumentDateAndPageRow: at a large font scale the two
        // values stack and the separator goes away with the row it separated.
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            PostScanReviewMetaSegment(
                icon = BeamIcons.Folder,
                value = folderValue,
                isEmpty = folderIsEmpty,
                description = "$folderLabel, $folderValue",
                onClick = actions.onFolderClick
            )
            PostScanReviewMetaSegment(
                icon = BeamIcons.Reminder,
                value = dueDateValue,
                isEmpty = info.dueDateValue == null,
                description = "$dueDateLabel, $dueDateValue",
                onClick = actions.onDueDateClick
            )
        }
        return
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PostScanReviewMetaSegment(
            icon = BeamIcons.Folder,
            value = folderValue,
            isEmpty = folderIsEmpty,
            description = "$folderLabel, $folderValue",
            onClick = actions.onFolderClick,
            modifier = Modifier.weight(1f, fill = false)
        )
        Text(
            text = " · ",
            style = BeamType.cardMeta,
            color = palette.textMuted
        )
        PostScanReviewMetaSegment(
            icon = BeamIcons.Reminder,
            value = dueDateValue,
            isEmpty = info.dueDateValue == null,
            description = "$dueDateLabel, $dueDateValue",
            onClick = actions.onDueDateClick,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

/**
 * One segment: icon plus value, read by a screen reader as a single node. An
 * empty segment is drawn in the accent colour because it is an invitation to act,
 * not a missing value.
 */
@Composable
private fun PostScanReviewMetaSegment(
    icon: ImageVector,
    value: String,
    isEmpty: Boolean,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = postScanPalette()
    val contentColor: Color = if (isEmpty) palette.primary else palette.textMuted
    Row(
        modifier = modifier
            .heightIn(min = BeamUi.minTouchTarget)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(BeamUi.iconSm)
        )
        Text(
            text = value,
            style = BeamType.cardMeta,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            // The segment already describes itself; without this the reader would
            // announce the value a second time.
            modifier = Modifier.clearAndSetSemantics { }
        )
    }
}

/**
 * Says that a value on the metadata line is a proposal rather than a choice.
 *
 * Only drawn while the Smart strip is hidden. Confirming just the name in the
 * Smart sheet hides the strip but leaves `proposedFolderName` standing, and
 * without this line that proposal would be indistinguishable from a folder the
 * user actually picked. While the strip is up it already says the same thing.
 */
@Composable
private fun PostScanReviewSuggestionMarker(
    info: PostScanDocumentInfo,
    showSuggestionMarkers: Boolean
) {
    if (!showSuggestionMarkers) return
    val markers = buildList {
        if (info.selectedFolderName == null && info.proposedFolderName != null) {
            add(stringResource(R.string.smart_proposed_folder))
        }
        if (info.dueDateIsSuggested) {
            add(stringResource(R.string.reminder_ocr_suggestion_title))
        }
    }
    if (markers.isEmpty()) return
    Text(
        text = markers.joinToString(separator = " · "),
        style = MaterialTheme.typography.labelMedium,
        color = postScanPalette().primary,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}
