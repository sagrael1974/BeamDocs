package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamThumbnail
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.LocalDocumentSharedTransition
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import com.rafaelpaula.beamdocs.documents.ui.viewer.documentSharedThumbnail

/**
 * The thumbnail of a document card plus its corner badges. The shared-element modifier is resolved
 * here, so the row itself does not need to know about the viewer transition.
 */
@Composable
internal fun DocumentCardThumbnail(
    document: DocumentUiModel,
    reminder: DocumentReminderUiModel?,
    isSelected: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
    onThumbnailLoadFailed: () -> Unit = {}
) {
    Box(modifier = modifier) {
        // A re-resolve returns the same readable path, so only the generation can restart a load
        // that already failed. It stays here and never reaches the image request.
        key(document.thumbnailGeneration) {
            BeamThumbnail(
                thumbnailUri = document.thumbnailUri,
                size = size,
                modifier = documentThumbnailTransitionModifier(document.id),
                hasSignature = document.isSignedCopy,
                onLoadFailed = onThumbnailLoadFailed
            )
        }
        DocumentThumbnailStatusIndicators(ocrStatus = document.ocrStatus)
        reminder?.let {
            ReminderThumbnailIndicator(
                reminder = it,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
        if (document.isFavorite) {
            FavoriteThumbnailIndicator(modifier = Modifier.align(Alignment.BottomEnd))
        }
        if (isSelected) {
            SelectedThumbnailIndicator(modifier = Modifier.align(Alignment.BottomEnd))
        }
    }
}

@Composable
private fun documentThumbnailTransitionModifier(documentId: Long): Modifier {
    val sharedTransition = LocalDocumentSharedTransition.current ?: return Modifier
    val key = sharedTransition.sourceKeyFor(documentId)
    return with(sharedTransition.transitionScope) {
        documentSharedThumbnail(
            modifier = Modifier,
            key = key,
            animatedVisibilityScope = sharedTransition.visibilityScope,
            enabled = sharedTransition.activeKey() == key,
            onSourceBoundsChanged = sharedTransition.onSourceThumbnailBoundsChanged
        )
    }
}

@Composable
private fun SelectedThumbnailIndicator(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .padding(BeamUi.space4)
            .size(BeamUi.iconMd),
        color = MaterialTheme.colorScheme.primary,
        shape = CircleShape,
        border = BorderStroke(BeamUi.borderThin * 2, MaterialTheme.colorScheme.surface)
    ) {
        Icon(
            imageVector = BeamIcons.Check,
            contentDescription = null,
            modifier = Modifier.padding(BeamUi.space4 / 2),
            tint = MaterialTheme.colorScheme.onPrimary
        )
    }
}

@Composable
private fun BoxScope.DocumentThumbnailStatusIndicators(
    ocrStatus: OcrStatus,
    modifier: Modifier = Modifier
) {
    val ocrLabelRes = ocrThumbnailStatusLabelRes(ocrStatus) ?: return
    val palette = BeamColors.current
    val (icon, containerColor, contentColor) = when (ocrStatus) {
        OcrStatus.PENDING,
        OcrStatus.PROCESSING -> Triple(
            BeamIcons.Processing,
            palette.badgeProcessingContainer,
            palette.badgeProcessingContent
        )
        OcrStatus.FAILED -> Triple(
            BeamIcons.Error,
            palette.badgeErrorContainer,
            palette.badgeErrorContent
        )
        OcrStatus.NONE,
        OcrStatus.DONE,
        OcrStatus.NO_TEXT -> return
    }
    DocumentThumbnailCornerIcon(
        icon = icon,
        contentDescription = stringResource(ocrLabelRes),
        containerColor = containerColor,
        contentColor = contentColor,
        modifier = modifier.align(Alignment.TopStart)
    )
}

@Composable
private fun FavoriteThumbnailIndicator(modifier: Modifier = Modifier) {
    val favoriteDescription = stringResource(R.string.favorites)
    val palette = BeamColors.current
    Icon(
        imageVector = BeamIcons.FavoriteFilled,
        contentDescription = null,
        tint = palette.badgeFavoriteContent,
        modifier = modifier
            .padding(5.dp)
            .size(16.dp)
            .semantics {
                contentDescription = favoriteDescription
            }
    )
}

@Composable
private fun ReminderThumbnailIndicator(
    reminder: DocumentReminderUiModel,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val reminderDescription =
        "${stringResource(R.string.reminders_screen_title)} ${reminder.formattedDueDate}"
    val overdue = reminder.status == ReminderStatus.OVERDUE
    DocumentThumbnailCornerIcon(
        icon = BeamIcons.Reminder,
        contentDescription = reminderDescription,
        containerColor = if (overdue) palette.overdueContainer else palette.badgeDeadlineContainer,
        contentColor = if (overdue) palette.overdueContent else palette.badgeDeadlineContent,
        borderColor = if (overdue) {
            palette.overdueBorder
        } else {
            palette.borderSoft.copy(alpha = if (palette.isDark) 0.60f else 0.72f)
        },
        modifier = modifier
    )
}

@Composable
private fun DocumentThumbnailCornerIcon(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Surface(
        modifier = modifier
            .padding(BeamUi.space4)
            .size(BeamUi.iconLg)
            .semantics {
                this.contentDescription = contentDescription
            },
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(
            BeamUi.borderHairline,
            borderColor ?: palette.borderSoft.copy(alpha = if (palette.isDark) 0.60f else 0.72f)
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm),
                tint = contentColor
            )
        }
    }
}

private fun ocrThumbnailStatusLabelRes(status: OcrStatus): Int? = when (status) {
    OcrStatus.NONE -> null
    OcrStatus.PENDING -> R.string.ocr_status_running
    OcrStatus.PROCESSING -> R.string.ocr_status_running
    OcrStatus.DONE -> null
    OcrStatus.NO_TEXT -> null
    OcrStatus.FAILED -> R.string.ocr_status_failed
}
