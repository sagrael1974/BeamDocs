package com.rafaelpaula.beamdocs.settings.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.isSpecified
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * One group of Settings rows, on the same group surface as the Foldery groups: `BeamSurface` owns
 * the fill and the single outline around the whole block (light only). A row inside it is never
 * outlined. The corner is the theme's `extraLarge` shape, 28 dp under Redesign B (Options in B, P2).
 */
@Composable
internal fun SettingsSectionCard(
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = BeamSurface.groupContainer,
        border = BeamSurface.groupBorder
    ) {
        Column(modifier = Modifier.padding(vertical = BeamUi.space6), content = content)
    }
}

/**
 * A root group: its heading outside the card, then the card (Options in B, P2). The heading is a
 * heading node for TalkBack and wraps instead of being cut.
 */
@Composable
internal fun SettingsGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space10)) {
        Text(
            text = title,
            style = BeamType.sectionHeader,
            color = settingsPalette().text,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space4)
                .semantics { heading() }
        )
        SettingsSectionCard(content = content)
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
    val atEnd: Boolean = false,
    /**
     * The row width from which the row is not compact. Unspecified is the shared
     * `settingsCompactRowBreakpoint`. The backup panel's folder row passes what its own words need
     * ([groupedRowWidthFor]), so its action stays beside the name where it fits (B1, the board).
     * A row that names it places [content] at its end from that width on even when the row itself
     * stays the target ([atEnd] false): the backup switch row keeps its tappable labels (B1, B3).
     */
    val besideFrom: Dp = Dp.Unspecified
) {
    /** Below this row width the row is compact: [besideFrom] when given, else the shared breakpoint. */
    val compactBelow: Dp
        get() = if (besideFrom.isSpecified) besideFrom else BeamUi.settingsCompactRowBreakpoint
}

/**
 * [iconDiscColor] is the icon disc's fill; unspecified is the group inset. A row on an inset panel
 * passes the card fill.
 */
@Composable
internal fun GroupedSettingsRow(
    icon: ImageVector?,
    title: String,
    subtitle: String? = null,
    trailing: GroupedRowTrailing = GroupedRowTrailing(),
    forceExpandedText: Boolean = false,
    last: Boolean = false,
    iconDiscColor: Color = Color.Unspecified,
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
            compactRow = maxWidth < trailing.compactBelow || forceExpandedText,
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
                        .padding(GroupedRowPadding),
                    verticalAlignment = if (adaptivePolicy.useLargeTextRows) {
                        Alignment.Top
                    } else {
                        Alignment.CenterVertically
                    },
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.settingsGroupedRowGap)
                ) {
                    icon?.takeIf { layout.showLeadingIcon }?.let { leadingIcon ->
                        GroupedRowLeadingIcon(icon = leadingIcon, discColor = iconDiscColor)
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
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textSub,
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
                            tint = palette.textSub,
                            modifier = Modifier.size(BeamUi.iconMd)
                        )
                    }
                }
                if (layout.trailingBelowRow) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = BeamUi.space12,
                                end = BeamUi.space16,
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

/**
 * The width a grouped row needs to keep [labelsWidth] for its labels beside a trailing control
 * [trailingWidth] wide, with or without a [leadingIcon]: the row's paddings, disc and gaps stay owned here.
 */
internal fun groupedRowWidthFor(labelsWidth: Dp, trailingWidth: Dp, leadingIcon: Boolean = true): Dp {
    val row = BeamUi.space12 + BeamUi.settingsGroupedRowGap + labelsWidth + trailingWidth + BeamUi.space16
    return if (leadingIcon) row + BeamUi.settingsRowIconDisc + BeamUi.settingsGroupedRowGap else row
}

/** The padding around a grouped row's line; a row that is a column (the theme choice) pads with it too. */
internal val GroupedRowPadding = PaddingValues(
    start = BeamUi.space12,
    end = BeamUi.space16,
    top = BeamUi.space8,
    bottom = BeamUi.space8
)

/** A grouped row drops its leading icon from a very large font scale on, so the title keeps its width. */
internal fun groupedRowShowsIcon(adaptivePolicy: BeamUi.AdaptivePolicy): Boolean =
    !adaptivePolicy.isVeryLargeFontScale

/** Where each part of a grouped row goes, once the width and the font scale are known. */
private data class GroupedRowLayout(
    val minHeight: Dp,
    val titleMaxLines: Int,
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
    hasIcon: Boolean,
    trailing: GroupedRowTrailing,
    clickable: Boolean
): GroupedRowLayout {
    val largeRows = adaptivePolicy.useLargeTextRows
    val showLeadingIcon = hasIcon && groupedRowShowsIcon(adaptivePolicy)
    val endWhenRoom = trailing.atEnd || trailing.besideFrom.isSpecified
    val trailingAtEnd = trailing.content != null && endWhenRoom && !largeRows && !compactRow
    val trailingBelowRow = trailing.content != null && !trailing.atEnd && largeRows
    val valueAtEnd = trailing.value != null && !largeRows && !compactRow
    return GroupedRowLayout(
        minHeight = if (largeRows) BeamUi.largeTextRowMinHeight else BeamUi.settingsGroupedRowMinHeight,
        // Three lines everywhere: beside a trailing value the long naming title needs them at 360 dp.
        titleMaxLines = 3,
        showLeadingIcon = showLeadingIcon,
        trailingAtEnd = trailingAtEnd,
        trailingBelowRow = trailingBelowRow,
        trailingInLabels = trailing.content != null && !trailingAtEnd && !trailingBelowRow,
        valueInLabels = trailing.value != null && !valueAtEnd,
        valueAtEnd = valueAtEnd,
        showChevron = trailing.content == null && (trailing.icon != null || clickable) &&
            !largeRows && !compactRow,
        dividerStart = if (showLeadingIcon) {
            BeamUi.space12 + BeamUi.settingsRowIconDisc + BeamUi.settingsGroupedRowGap
        } else {
            BeamUi.space12
        }
    )
}

/**
 * The icon in a 44 dp disc (Options in B, P2). The disc is the group inset fill, one step off the
 * card in both modes, and the icon is `iconPrimary`: 15:1 on the disc in light, 14.7:1 in dark.
 * The disc is neutral for every row, so Smart naming does not borrow the Pro colours. On the backup
 * card's inset panel the disc takes the card fill instead (B1, the board), still one step off its ground.
 */
@Composable
internal fun GroupedRowLeadingIcon(icon: ImageVector, discColor: Color = Color.Unspecified) {
    Box(
        modifier = Modifier
            .size(BeamUi.settingsRowIconDisc)
            .background(color = discColor.takeOrElse { BeamSurface.groupInset }, shape = CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = BeamColors.current.iconPrimary,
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
        GroupedRowTitle(title = title, maxLines = layout.titleMaxLines)
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = palette.textSub
                // No line limit: a description is never cut, it wraps and the row grows (UI System, Settings).
            )
        }
        if (layout.valueInLabels) {
            Text(
                text = trailing.value.orEmpty(),
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSub,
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

/** The bold title of a grouped row, the one look every row title and the theme choice's title share. */
@Composable
internal fun GroupedRowTitle(title: String, maxLines: Int, modifier: Modifier = Modifier) {
    Text(
        text = title,
        modifier = modifier,
        style = MaterialTheme.typography.titleMedium,
        color = settingsPalette().text,
        fontWeight = FontWeight.Bold,
        maxLines = maxLines,
        overflow = TextOverflow.Clip
    )
}
