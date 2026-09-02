package com.rafaelpaula.beamdocs.documents.ui.list.home.hero

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled

/** The ambient scan illustration of the home empty state. */
@Composable
internal fun SmartSnapHero(
    modifier: Modifier = Modifier
) {
    val beamColors = BeamColors.current
    val scene = smartSnapSceneOf(rememberSmartSnapProgress())
    val palette = SmartSnapPalette(
        cornerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
        actionColor = beamColors.primary,
        semanticColor = beamColors.secondary,
        semanticContainer = beamColors.secondaryCont
    )
    Box(
        modifier = modifier.aspectRatio(0.95f),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawSmartSnapScene(scene = scene, palette = palette)
        }
        PdfReadyBadge(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = 82.dp, y = 88.dp)
                .graphicsLayer {
                    alpha = scene.badgeProgress
                    translationY = (1f - scene.badgeProgress) * 10.dp.toPx()
                    scaleX = 0.98f + scene.badgeProgress * 0.02f
                    scaleY = 0.98f + scene.badgeProgress * 0.02f
                }
        )
    }
}

/**
 * Runs the one-shot ambient animation, or snaps straight to the end state when the user asked for
 * reduced motion.
 */
@Composable
private fun rememberSmartSnapProgress(): Float {
    val animationProgress = remember { Animatable(0f) }
    val reducedMotionEnabled = rememberBeamReducedMotionEnabled()
    LaunchedEffect(reducedMotionEnabled) {
        if (reducedMotionEnabled) {
            animationProgress.snapTo(1f)
        } else {
            animationProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = BeamMotion.durationAmbientHomeEmpty)
            )
        }
    }
    val progress by animationProgress.asState()
    return progress
}

@Composable
private fun PdfReadyBadge(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(BeamRadius.lg),
        color = BeamSurface.surface.copy(alpha = 0.92f),
        border = BorderStroke(
            width = BeamUi.borderThin,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.56f)
        ),
        tonalElevation = 0.dp,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.empty_welcome_badge_format),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = stringResource(R.string.empty_welcome_badge_status),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
            Spacer(Modifier.size(BeamUi.space8))
            Box(
                modifier = Modifier
                    .size(BeamUi.space32)
                    .clip(RoundedCornerShape(BeamRadius.pill))
                    .border(
                        width = BeamUi.borderThin,
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(BeamRadius.pill)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = BeamIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
            }
        }
    }
}
