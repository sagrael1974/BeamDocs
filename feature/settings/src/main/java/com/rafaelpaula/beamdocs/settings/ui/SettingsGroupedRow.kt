package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * One group of Settings rows, on the same group surface as the Foldery groups: `BeamSurface` owns
 * the fill and the single outline around the whole block. A row inside it is never outlined.
 */
@Composable
internal fun SettingsSectionCard(
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(BeamRadius.lg),
        color = BeamSurface.groupContainer,
        border = BeamSurface.groupBorder
    ) {
        Column(content = content)
    }
}

/**
 * What a grouped row shows on its trailing edge.
 *
 * These used to be four separate parameters. They belong together: they are alternatives for the
 * same slot, and whether the row itself stays clickable depends on [atEnd].
 */
internal data class GroupedRowTrailing(
    val icon: ImageVector? = null,
    val value: String? = null,
    val content: (@Composable () -> Unit)? = null,
    /** A control placed at the end owns the tap, so the row around it must not also be clickable. */
    val atEnd: Boolean = false
)

@Composable
internal fun GroupedSettingsRow(
    icon: ImageVector?,
    title: String,
    subtitle: String? = null,
    trailing: GroupedRowTrailing = GroupedRowTrailing(),
    forceExpandedText: Boolean = false,
    last: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val palette = settingsPalette()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val adaptivePolicy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val layout = groupedRowLayoutFor(
            adaptivePolicy = adaptivePolicy,
            compactRow = maxWidth < BeamUi.settingsCompactRowBreakpoint || forceExpandedText,
            forceExpandedText = forceExpandedText,
            hasIcon = icon != null,
            trailing = trailing,
            clickable = onClick != null
        )

        Column {
            // The click area spans the row and whatever moved below it, so a trailing label that drops
            // under the labels at large text stays as tappable as it is inside the row at normal size.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (onClick != null && !trailing.atEnd) {
                            Modifier.clickable(
                                role = Role.Button,
                                onClickLabel = title,
                                onClick = onClick
                            )
                        } else {
                            Modifier
                        }
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = layout.minHeight)
                        .padding(
                            horizontal = BeamUi.space20,
                            vertical = BeamUi.settingsRowVerticalPadding
                        ),
                    verticalAlignment = if (adaptivePolicy.useLargeTextRows) {
                        Alignment.Top
                    } else {
                        Alignment.CenterVertically
                    },
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
                ) {
                    icon?.takeIf { layout.showLeadingIcon }?.let { leadingIcon ->
                        GroupedRowLeadingIcon(icon = leadingIcon, palette = palette)
                    }
                    GroupedRowLabels(
                        title = title,
                        subtitle = subtitle,
                        trailing = trailing,
                        layout = layout,
                        palette = palette,
                        modifier = Modifier.weight(1f)
                    )
                    if (layout.valueAtEnd) {
                        Text(
                            text = trailing.value.orEmpty(),
                            modifier = Modifier.widthIn(max = BeamUi.settingsTrailingValueMaxWidth),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted,
                            textAlign = TextAlign.End,
                            maxLines = 2,
                            overflow = TextOverflow.Clip
                        )
                    }
                    if (layout.trailingAtEnd) {
                        trailing.content?.invoke()
                    }
                    if (layout.showChevron) {
                        Icon(
                            imageVector = trailing.icon ?: BeamIcons.ChevronRight,
                            contentDescription = null,
                            tint = palette.textTertiary,
                            modifier = Modifier.size(BeamUi.iconMd)
                        )
                    }
                }
                if (layout.trailingBelowRow) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = BeamUi.space20,
                                end = BeamUi.space20,
                                bottom = BeamUi.space12
                            ),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        trailing.content?.invoke()
                    }
                }
            }
            if (!last) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = layout.dividerStart),
                    thickness = BeamUi.borderHairline,
                    color = palette.borderSoft
                )
            }
        }
    }
}

/** Where each part of a grouped row goes, once the width and the font scale are known. */
private data class GroupedRowLayout(
    val minHeight: Dp,
    val titleMaxLines: Int,
    val subtitleMaxLines: Int,
    val clipSubtitle: Boolean,
    val showLeadingIcon: Boolean,
    val trailingAtEnd: Boolean,
    val trailingBelowRow: Boolean,
    val trailingInLabels: Boolean,
    val valueInLabels: Boolean,
    val valueAtEnd: Boolean,
    val showChevron: Boolean,
    val dividerStart: Dp
)

/**
 * At large font scales and on narrow widths a row stops being a single line: the trailing control
 * moves below the labels and the chevron disappears, because neither survives a wrapped title.
 */
private fun groupedRowLayoutFor(
    adaptivePolicy: BeamUi.AdaptivePolicy,
    compactRow: Boolean,
    forceExpandedText: Boolean,
    hasIcon: Boolean,
    trailing: GroupedRowTrailing,
    clickable: Boolean
): GroupedRowLayout {
    val largeRows = adaptivePolicy.useLargeTextRows
    val showLeadingIcon = hasIcon && !adaptivePolicy.isVeryLargeFontScale
    val trailingAtEnd = trailing.content != null && trailing.atEnd && !largeRows && !compactRow
    val trailingBelowRow = trailing.content != null && !trailing.atEnd && largeRows
    val valueAtEnd = trailing.value != null && !largeRows && !compactRow
    return GroupedRowLayout(
        minHeight = if (largeRows) BeamUi.largeTextRowMinHeight else BeamUi.settingsRowMinHeight,
        titleMaxLines = if (compactRow || largeRows) 3 else 2,
        subtitleMaxLines = when {
            forceExpandedText -> 5
            compactRow -> 3
            adaptivePolicy.isExtremeFontScale -> 3
            adaptivePolicy.isVeryLargeFontScale -> 3
            else -> 2
        },
        clipSubtitle = compactRow,
        showLeadingIcon = showLeadingIcon,
        trailingAtEnd = trailingAtEnd,
        trailingBelowRow = trailingBelowRow,
        trailingInLabels = trailing.content != null && !trailingAtEnd && !trailingBelowRow,
        valueInLabels = trailing.value != null && !valueAtEnd,
        valueAtEnd = valueAtEnd,
        showChevron = trailing.content == null && (trailing.icon != null || clickable) &&
            !largeRows && !compactRow,
        dividerStart = if (showLeadingIcon) {
            BeamUi.space20 + BeamUi.settingsRowIconContainer + BeamUi.space12
        } else {
            BeamUi.space20
        }
    )
}

/**
 * A plain icon in a fixed slot, as in the Foldery rows. It used to sit in a tinted container, and
 * the Sparkle icon borrowed the Pro colours there although Smart naming is not a Pro feature.
 */
@Composable
private fun GroupedRowLeadingIcon(icon: ImageVector, palette: SettingsPalette) {
    Box(
        modifier = Modifier.size(BeamUi.settingsRowIconContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.iconSecondary,
            modifier = Modifier.size(BeamUi.iconLg)
        )
    }
}

@Composable
private fun GroupedRowLabels(
    title: String,
    subtitle: String?,
    trailing: GroupedRowTrailing,
    layout: GroupedRowLayout,
    palette: SettingsPalette,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            maxLines = layout.titleMaxLines,
            overflow = TextOverflow.Clip
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted,
                maxLines = layout.subtitleMaxLines,
                overflow = if (layout.clipSubtitle) TextOverflow.Clip else TextOverflow.Ellipsis
            )
        }
        if (layout.valueInLabels) {
            Text(
                text = trailing.value.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Clip
            )
        }
        if (layout.trailingInLabels) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = BeamUi.space8),
                contentAlignment = Alignment.CenterStart
            ) {
                trailing.content?.invoke()
            }
        }
    }
}
