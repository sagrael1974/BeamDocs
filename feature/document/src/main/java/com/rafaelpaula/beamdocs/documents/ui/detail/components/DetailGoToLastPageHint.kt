package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamPageOverlaySurface
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Signing-mode hint anchored to the viewport bottom. Own composable so the
 * scopeless [AnimatedVisibility] overload resolves — at the call site both a
 * ColumnScope and a BoxScope are in implicit scope.
 */
@Composable
internal fun DetailGoToLastPageHint(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(BeamMotion.standard()) +
            slideInVertically(BeamMotion.standard()) { it },
        exit = fadeOut(BeamMotion.fast()) +
            slideOutVertically(BeamMotion.fast()) { it }
    ) {
        BeamPageOverlaySurface(
            onClick = onClick,
            modifier = Modifier
                .padding(bottom = BeamUi.space12)
                .defaultMinSize(minHeight = BeamUi.minTouchTarget)
        ) {
            Icon(
                BeamIcons.ChevronDown,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Spacer(Modifier.width(BeamUi.space8))
            Text(
                text = stringResource(R.string.signature_go_to_last_page),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
