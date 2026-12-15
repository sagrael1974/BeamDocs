package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomBarSurface
import com.rafaelpaula.beamdocs.core.ui.components.BeamNavigationBarContrastOff
import com.rafaelpaula.beamdocs.core.ui.components.beamBottomBarSurface
import com.rafaelpaula.beamdocs.core.ui.components.drawBeamBottomBarSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The editor's docked bar: a bar docked to the bottom edge on its own [surface] (plan 2.4,
 * K1 Grafit), laid out above the navigation-bar inset, like the rest of Detail, and
 * painting its surface down through the inset to the screen edge. The reading dock, the
 * opening placeholder and the Original dock float in [DetailDockCapsule] instead
 * (`podglad-b-screen`); the editor's tool bar keeps this band.
 */
@Composable
internal fun DetailRailShell(
    height: Dp,
    modifier: Modifier = Modifier,
    surface: BeamBottomBarSurface = beamBottomBarSurface(),
    content: @Composable ColumnScope.() -> Unit
) {
    BeamNavigationBarContrastOff(enabled = BeamColors.current.isDark)
    val navigationBarInsetPx = WindowInsets.navigationBars.getBottom(LocalDensity.current).toFloat()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind { drawBeamBottomBarSurface(surface, extendBottomPx = navigationBarInsetPx) }
            .padding(
                start = DetailRailSideMargin,
                top = DetailRailTopMargin,
                end = DetailRailSideMargin,
                bottom = BeamUi.space12
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = DetailBottomRailMaxWidth)
                .height(height),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4),
            content = content
        )
    }
}

/** What TalkBack hears from a rail action, the dock's and the editor's tools alike. */
internal fun Modifier.detailRailActionSemantics(spec: DetailRailActionSpec, enabled: Boolean): Modifier =
    semantics(mergeDescendants = true) {
        contentDescription = spec.contentDescription
        role = Role.Button
        spec.isSelected?.let { selected = it }
        if (!enabled) {
            disabled()
        }
    }
