package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.layout.wholeWordRoleIndex
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The one look of an empty state in Redesign B (`puste-stany-b`): [art] ([EmptyStateTile] or
 * [EmptyStateIllustration]), the title, an optional [body] and [actions] ([EmptyStatePrimaryAction],
 * [EmptyStateTonalAction]), centred one under the other. Where it stands and whether it scrolls is
 * the caller's; [EmptyStateViewport] is the block alone on a page.
 */
@Composable
internal fun EmptyStateBlock(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    art: (@Composable () -> Unit)? = null,
    /** Under [art]; [EmptyStateIllustrationGap] for an illustration, whose drawing stops short of its box. */
    artGap: Dp = BeamUi.space20,
    actions: (@Composable ColumnScope.() -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (art != null) {
            art()
            Spacer(Modifier.height(artGap))
        }
        EmptyStateTitle(title)
        if (body != null) {
            Spacer(Modifier.height(BeamUi.space12))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = BeamColors.current.textSub,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = BeamUi.emptyStateBodyMaxWidth)
            )
        }
        if (actions != null) {
            Spacer(Modifier.height(BeamUi.space24))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BeamUi.space10),
                content = actions
            )
        }
    }
}

/** The search no-results title style; it steps down only when one of its words would break. */
@Composable
private fun EmptyStateTitle(title: String) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val roles = emptyStateTitleRoles(MaterialTheme.typography)
        val measurer = rememberTextMeasurer()
        val available = constraints.maxWidth
        val index = remember(title, roles, available, measurer) {
            measurer.wholeWordRoleIndex(title, roles, available)
        }
        Text(
            text = title,
            style = roles[index],
            color = BeamColors.current.text,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { heading() }
        )
    }
}

/** Existing roles of the theme, largest first: 26, 24, 22, 19 and 16 sp in Redesign B. */
internal fun emptyStateTitleRoles(typography: Typography): List<TextStyle> = listOf(
    typography.headlineLarge,
    typography.headlineMedium,
    typography.headlineSmall,
    typography.titleLarge,
    typography.titleMedium
)

/** The icon tile above an empty state, neutral unless the state has a colour of its own (Terminy). */
@Composable
internal fun EmptyStateTile(
    icon: ImageVector,
    container: Color = BeamColors.current.surfaceRaised,
    content: Color = BeamColors.current.textSub,
    outline: BorderStroke? = null
) {
    val shape = RoundedCornerShape(BeamUi.emptyStateTileRadius)
    Box(
        modifier = Modifier
            .size(BeamUi.emptyStateTile)
            .background(container, shape)
            .then(if (outline != null) Modifier.border(outline, shape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(BeamUi.emptyStateTileIcon)
        )
    }
}

/** The state's main way on: the filled pill with an icon. */
@Composable
internal fun EmptyStatePrimaryAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    val palette = BeamColors.current
    Button(
        onClick = onClick,
        modifier = Modifier.heightIn(min = BeamUi.emptyStatePrimaryMinHeight),
        shape = RoundedCornerShape(BeamRadius.pill),
        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
        contentPadding = PaddingValues(
            start = BeamUi.space20,
            top = BeamUi.space8,
            end = BeamUi.space24,
            bottom = BeamUi.space8
        )
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(BeamUi.emptyStatePrimaryIcon))
        Spacer(Modifier.size(BeamUi.space10))
        Text(text = label, style = BeamType.primaryActionLabel, textAlign = TextAlign.Center)
    }
}

/** The second action, and the one way out of an empty list: the tonal pill. */
@Composable
internal fun EmptyStateTonalAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val palette = BeamColors.current
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = BeamUi.minTouchTarget),
        shape = RoundedCornerShape(BeamRadius.pill),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.primaryCont,
            contentColor = palette.onPrimaryCont
        ),
        contentPadding = PaddingValues(
            start = if (icon == null) BeamUi.space20 else BeamUi.space16,
            top = BeamUi.space8,
            end = BeamUi.space20,
            bottom = BeamUi.space8
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(BeamUi.iconMd))
            Spacer(Modifier.size(BeamUi.space8))
        }
        Text(text = label, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
    }
}

/**
 * A page that holds only an empty state: [content] centres in the height it gets and scrolls when it
 * does not fit. [content] receives that height.
 */
@Composable
internal fun EmptyStateViewport(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    content: @Composable ColumnScope.(availableHeight: Dp) -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val availableHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .then(if (constraints.hasBoundedHeight) Modifier.heightIn(min = availableHeight) else Modifier)
                .padding(contentPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            content(availableHeight)
        }
    }
}
