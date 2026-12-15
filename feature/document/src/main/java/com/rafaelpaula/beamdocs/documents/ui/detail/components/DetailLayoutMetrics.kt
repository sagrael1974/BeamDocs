package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Immutable
internal data class DetailLayoutMetrics(
    val workspace: DetailWorkspaceLayout,
    val bottomChrome: DetailBottomChrome,
    val actionLabels: List<String>
)

internal val LocalDetailLayoutMetrics = staticCompositionLocalOf<DetailLayoutMetrics> {
    error("Detail components require ProvideDetailLayoutMetrics")
}

/** One measurement owner per rendered Detail tree: `DocumentDetailScreen` provides it from Loading on. */
@Composable
internal fun ProvideDetailLayoutMetrics(content: @Composable () -> Unit) {
    val metrics = rememberDetailLayoutMetrics()
    CompositionLocalProvider(LocalDetailLayoutMetrics provides metrics, content = content)
}

@Composable
internal fun detailRailActionLabels(): List<String> = LocalDetailLayoutMetrics.current.actionLabels

@Composable
private fun rememberDetailLayoutMetrics(): DetailLayoutMetrics {
    val configuration = LocalConfiguration.current
    val windowWidth = configuration.screenWidthDp.dp
    val windowHeight = configuration.screenHeightDp.dp
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelMedium
    val direction = LocalLayoutDirection.current
    val resolver = LocalFontFamilyResolver.current
    val measurer = rememberTextMeasurer()
    val labels = listOf(
        stringResource(R.string.post_scan_action_share),
        stringResource(R.string.fill_sign_action_short),
        stringResource(R.string.post_scan_action_add_reminder),
        stringResource(R.string.post_scan_action_more)
    )
    // Reading the resolved font also invalidates our memoized widths when an async font loads.
    val typeface = resolver.resolve(
        fontFamily = style.fontFamily,
        fontWeight = style.fontWeight ?: FontWeight.Normal,
        fontStyle = style.fontStyle ?: FontStyle.Normal,
        fontSynthesis = style.fontSynthesis ?: FontSynthesis.All
    ).value
    val labelWidths = remember(labels, style, density, direction, resolver, measurer, typeface) {
        labels.mapIndexed { index, label ->
            with(density) {
                measurer.measure(
                    text = AnnotatedString(label),
                    // Share is the reading dock's emphasised action and is drawn heavier.
                    style = if (index == 0) style.copy(fontWeight = DetailEmphasizedLabelWeight) else style,
                    maxLines = 1,
                    softWrap = false
                ).size.width.toDp() + BeamUi.space8
            }
        }
    }
    val ocrLineHeight = with(density) { MaterialTheme.typography.titleSmall.lineHeight.toDp() }
    return remember(windowWidth, windowHeight, density, labels, labelWidths, ocrLineHeight) {
        val workspace = detailWorkspaceLayoutFor(
            windowWidth = windowWidth,
            windowHeight = windowHeight,
            fontScale = density.fontScale,
            railFitsOneRow = { columnWidth ->
                detailDockLayoutFor(detailRailInnerWidth(columnWidth), labelWidths) ==
                    BeamLabelledBarLayout.SingleRow
            }
        )
        val railRoom = if (workspace.isSideBySide) workspace.sideColumnWidth else windowWidth
        val layout = detailDockLayoutFor(detailRailInnerWidth(railRoom), labelWidths)
        val ocrSlotHeight = detailOcrDockSlotHeight(ocrLineHeight)
        DetailLayoutMetrics(
            workspace = workspace,
            bottomChrome = DetailBottomChrome(
                dockLayout = layout,
                ocrDockSlotHeight = ocrSlotHeight,
                railHeight = detailBottomRailShellHeight(density.fontScale, layout),
                signingChromeHeight = detailSigningBottomChromeHeight(density.fontScale, layout, ocrSlotHeight)
            ),
            actionLabels = labels
        )
    }
}
