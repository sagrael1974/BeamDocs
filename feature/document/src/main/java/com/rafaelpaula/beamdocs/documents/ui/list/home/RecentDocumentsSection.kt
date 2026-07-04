package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import coil.compose.SubcomposeAsyncImage
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun RecentDocumentsSection(
    documents: List<DocumentUiModel>,
    cardSpacing: Dp = BeamUi.space8,
    showViewAll: Boolean = documents.size > 3,
    onViewAllClick: () -> Unit,
    selectedIds: Set<Long> = emptySet(),
    onDocumentClick: (DocumentUiModel) -> Unit,
    onDocumentLongClick: (DocumentUiModel) -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit
) {
    Column {
        BeamSectionHeader(
            title = stringResource(R.string.home_recent_scans),
            actionText = if (showViewAll) stringResource(R.string.view_all) else null,
            onActionClick = if (showViewAll) onViewAllClick else null,
            titleStyle = MaterialTheme.typography.titleMedium,
            titleFontWeight = FontWeight.SemiBold,
            showActionChevron = true
        )
        Spacer(Modifier.height(BeamUi.space12))
        BoxWithConstraints {
            val listState = rememberLazyListState()
            val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
            val cardWidth = (maxWidth - HOME_RECENT_CARD_PEEK).coerceIn(
                minimumValue = HOME_RECENT_CARD_MIN_WIDTH,
                maximumValue = HOME_RECENT_CARD_MAX_WIDTH
            )
            LazyRow(
                state = listState,
                flingBehavior = snapFlingBehavior,
                horizontalArrangement = Arrangement.spacedBy(cardSpacing)
            ) {
                items(
                    items = documents,
                    key = { document -> document.id }
                ) { document ->
                    RecentScanCarouselCard(
                        document = document,
                        selectedIds = selectedIds,
                        modifier = Modifier.width(cardWidth),
                        onDocumentClick = onDocumentClick,
                        onDocumentLongClick = onDocumentLongClick,
                        onAction = onAction,
                        onRequestThumbnail = onRequestThumbnail
                    )
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun RecentScanCarouselCard(
    document: DocumentUiModel,
    selectedIds: Set<Long>,
    modifier: Modifier = Modifier,
    onDocumentClick: (DocumentUiModel) -> Unit,
    onDocumentLongClick: (DocumentUiModel) -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit
) {
    LaunchedEffect(document.id, document.thumbnailRef, document.thumbnailUri) {
        onRequestThumbnail(document.id, document.thumbnailRef)
    }
    val palette = BeamColors.current
    val isSelected = document.id in selectedIds
    val selectionState = stringResource(
        if (isSelected) R.string.cd_document_selected else R.string.cd_document_not_selected
    )
    var showQuickActionMenu by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(BeamRadius.lg)

    Surface(
        modifier = modifier,
        color = palette.surfaceVar,
        contentColor = palette.text,
        shape = cardShape,
        border = BorderStroke(
            width = BeamUi.borderThin,
            color = if (palette.isDark) palette.outlineStrong else palette.borderSoft
        ),
        shadowElevation = BeamElevation.raised
    ) {
        Column(
            modifier = Modifier
                .semantics {
                    selected = isSelected
                    stateDescription = selectionState
                }
                .combinedClickable(
                    onClick = {
                        if (selectedIds.isNotEmpty()) {
                            onDocumentLongClick(document)
                        } else {
                            onDocumentClick(document)
                        }
                    },
                    onLongClick = { showQuickActionMenu = true }
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(HOME_RECENT_PREVIEW_ASPECT_RATIO)
                    .padding(BeamUi.space8)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    HomeRecentPreviewImage(
                        thumbnailUri = document.thumbnailUri,
                        contentDescription = document.displayName,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (document.requiresSignature && !document.isSignedCopy) {
                        SignatureStatusPreviewBadge(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(BeamUi.space12)
                        )
                    }
                    if (isSelected) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(BeamUi.space12)
                                .size(BeamUi.minTouchTarget),
                            color = palette.primary,
                            contentColor = palette.onPrimary,
                            shape = CircleShape,
                            border = BorderStroke(BeamUi.borderThin, palette.surface)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(BeamUi.iconMd)
                                )
                            }
                        }
                    }
                    HomeRecentFavoriteButton(
                        isFavorite = document.isFavorite,
                        onClick = {
                            onAction(DocumentsAction.ToggleFavorite(document.id, !document.isFavorite))
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(BeamUi.space8)
                    )
                    HomeDocumentMenu(
                        document = document,
                        onAction = onAction,
                        expandedFromParent = showQuickActionMenu,
                        onParentExpandedChange = { showQuickActionMenu = it },
                        showButton = false,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(BeamUi.space8)
                    )
                }
            }
            Column(
                modifier = Modifier.padding(
                    start = BeamUi.space12,
                    end = BeamUi.space12,
                    bottom = BeamUi.space12
                ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Text(
                    text = document.displayName,
                    style = BeamType.cardTitle,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        document.formattedDate,
                        pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount),
                        document.folderName
                    ).joinToString(" - "),
                    style = BeamType.cardMeta,
                    color = palette.textSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HomeRecentPreviewImage(
    thumbnailUri: String?,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(BeamRadius.md))
            .background(if (palette.isDark) palette.surfaceMuted else palette.surfaceRaised)
            .border(BeamUi.borderHairline, palette.borderSoft, RoundedCornerShape(BeamRadius.md)),
        contentAlignment = Alignment.Center
    ) {
        if (thumbnailUri != null) {
            SubcomposeAsyncImage(
                model = thumbnailUri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (palette.isDark) palette.surfaceMuted else palette.surfaceRaised)
                    )
                },
                error = {
                    HomeRecentPdfPlaceholder()
                }
            )
        } else {
            HomeRecentPdfPlaceholder()
        }
    }
}

@Composable
private fun HomeRecentPdfPlaceholder() {
    val palette = BeamColors.current
    Icon(
        imageVector = Icons.Default.Description,
        contentDescription = null,
        tint = palette.textSub,
        modifier = Modifier.size(BeamUi.iconLg)
    )
}

@Composable
private fun HomeRecentFavoriteButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val scale = remember { Animatable(1f) }
    var hasFavoriteStateSettled by remember { mutableStateOf(false) }
    LaunchedEffect(isFavorite) {
        if (!hasFavoriteStateSettled) {
            hasFavoriteStateSettled = true
            return@LaunchedEffect
        }
        scale.snapTo(1f)
        scale.animateTo(1.15f, animationSpec = spring(stiffness = 700f, dampingRatio = 0.62f))
        scale.animateTo(1f, animationSpec = spring(stiffness = 650f, dampingRatio = 0.78f))
    }
    val label = stringResource(
        if (isFavorite) R.string.cd_remove_from_favorites else R.string.cd_add_to_favorites
    )
    Box(modifier = modifier.size(BeamUi.minTouchTarget)) {
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(HOME_RECENT_FAVORITE_BADGE_SIZE),
            color = palette.surface.copy(alpha = if (palette.isDark) 0.90f else 0.94f),
            contentColor = if (isFavorite) palette.primary else palette.textSub,
            shape = CircleShape,
            border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = null,
                    modifier = Modifier
                        .size(HOME_RECENT_FAVORITE_ICON_SIZE)
                        .graphicsLayer {
                            scaleX = scale.value
                            scaleY = scale.value
                        }
                )
            }
        }
        IconButton(
            onClick = onClick,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                contentDescription = label,
                tint = Color.Transparent,
                modifier = Modifier.size(HOME_RECENT_FAVORITE_ICON_SIZE)
            )
        }
    }
}

@Composable
private fun SignatureStatusPreviewBadge(
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Surface(
        modifier = modifier.size(BeamUi.minTouchTarget),
        color = palette.badgePendingContainer,
        contentColor = palette.badgePendingContent,
        shape = CircleShape,
        border = BorderStroke(BeamUi.borderThin, palette.badgePendingContent.copy(alpha = 0.24f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.Draw,
                contentDescription = stringResource(R.string.pending_signature_status),
                modifier = Modifier.size(BeamUi.iconMd)
            )
        }
    }
}

private val HOME_RECENT_CARD_PEEK = 56.dp
private val HOME_RECENT_CARD_MIN_WIDTH = 248.dp
private val HOME_RECENT_CARD_MAX_WIDTH = 320.dp
private val HOME_RECENT_FAVORITE_BADGE_SIZE = 28.dp
private val HOME_RECENT_FAVORITE_ICON_SIZE = 16.dp
private const val HOME_RECENT_PREVIEW_ASPECT_RATIO = 0.75f
