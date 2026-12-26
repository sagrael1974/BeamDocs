package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSigningOnPaper
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import com.rafaelpaula.beamdocs.signatures.policy.ResizeFactor
import kotlin.math.roundToInt

/**
 * The selected element's actions, in a white pill with a sapphire edge ([BeamSigningOnPaper]) right
 * above it with an arrow pointing at it, below it when there is no room above. Icons only, each a 48 dp target that names
 * itself to TalkBack and shows its name on a long press: Edit for a text or date, Change for
 * the signature, then − and + (the drag-free resize of WCAG 2.2 SC 2.5.7, off at the bound
 * it would not pass), Remove and Done, which clears the selection and saves nothing.
 *
 * It fills the area the page is shown in, outside the page's zoom, and follows the element
 * through pan and zoom from where [SigningSelectionAnchor] says it is. It shows nothing while
 * no element is selected, while one is typed, while saving, and while the selected element
 * is out of view. Beside a page too narrow for it the host docks it instead
 * ([SigningDockedSelectionToolbar]).
 */
@Composable
internal fun SigningSelectionToolbar(
    session: SignDocumentSession,
    onChangeSignature: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state = session.state
    var area by remember { mutableStateOf<Rect?>(null) }
    Box(
        modifier = modifier
            .onGloballyPositioned { area = it.boundsInRootUnclipped() }
            .semantics {
                isTraversalGroup = true
                traversalIndex = SelectionToolbarTraversalIndex
            }
    ) {
        val selected = toolbarElement(state) ?: return@Box
        val anchor = session.selectionAnchor.bounds
        val view = area
        if (anchor == null || anchor.elementId != selected.id || view == null) return@Box
        val element = ToolbarRect(
            left = anchor.inRoot.left - view.left,
            top = anchor.inRoot.top - view.top,
            right = anchor.inRoot.right - view.left,
            bottom = anchor.inRoot.bottom - view.top
        )
        // Decided here, not by leaving the toolbar unplaced: an unplaced toolbar would still
        // be in the semantics tree, where TalkBack finds actions for an element out of view.
        if (!element.overlaps(view.width, view.height)) return@Box
        SelectionToolbarLayout(element = element) {
            SelectionToolbarArrow()
            SelectionToolbarActions(
                element = selected,
                session = session,
                onChangeSignature = onChangeSignature
            )
        }
    }
}

/**
 * The same actions standing still, centred in the host's column beside a landscape page: there
 * the page is narrower than the toolbar, which would hang off it over the page's own fields
 * (Rafael, A065 QA 2026-10-25). No arrow, no following; shown under the same conditions.
 */
@Composable
internal fun SigningDockedSelectionToolbar(
    session: SignDocumentSession,
    onChangeSignature: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selected = toolbarElement(session.state) ?: return
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        SelectionToolbarActions(element = selected, session = session, onChangeSignature = onChangeSignature)
    }
}

/** The element the toolbar is for: the selected one, unless it is being typed or saved. */
private fun toolbarElement(state: SignDocumentUiState): SigningElement? {
    if (state.isSaving || state.saveCompleted || state.textDraft != null) return null
    return state.elements.firstOrNull { it.id == state.selectedElementId }
}

/**
 * Places the arrow and the actions per [SelectionToolbarPlacement]. The arrow is drawn
 * pointing down and turned over when the toolbar sits below the element; over the element
 * it has nothing to point at and is left out.
 */
@Composable
private fun SelectionToolbarLayout(element: ToolbarRect, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val metrics = with(density) {
        ToolbarPlacementMetrics(
            // Plus the inset: the touch area reaches past the drawn pill and must not cover more of
            // a neighbouring element than the arrow's height leaves free.
            gapAbove = (SignatureFrameStyle.padding + BeamUi.space4 + SelectionToolbarInset).toPx(),
            // Past the knob's touch area, which reaches half a target below the frame's corner.
            gapBelow = (SignatureFrameStyle.padding + BeamUi.minTouchTarget / 2 + BeamUi.space4 + SelectionToolbarInset).toPx(),
            margin = BeamUi.space8.toPx(),
            // The arrow stays on the straight part of the edge, clear of the round ends.
            arrowInset = (SelectionToolbarInset + SelectionToolbarRadius + SelectionToolbarArrowWidth / 2).toPx()
        )
    }
    // The arrow starts inside the pill's edge, which lies this far inside the actions' touch area.
    val arrowOverlap = with(density) { (SelectionToolbarInset + SelectionToolbarBorder + BeamUi.borderHairline).roundToPx() }
    Layout(content = content, modifier = Modifier.fillMaxSize()) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val arrow = measurables[0].measure(loose)
        val actions = measurables[1].measure(loose)
        val placement = SelectionToolbarPlacement.place(
            element = element,
            viewWidth = constraints.maxWidth.toFloat(),
            viewHeight = constraints.maxHeight.toFloat(),
            toolbarWidth = actions.width.toFloat(),
            toolbarHeight = (actions.height + arrow.height - arrowOverlap).toFloat(),
            metrics = metrics
        )
        layout(constraints.maxWidth, constraints.maxHeight) {
            if (placement == null) return@layout
            val x = placement.x.roundToInt()
            val y = placement.y.roundToInt()
            val arrowX = x + (placement.arrowX - arrow.width / 2f).roundToInt()
            when (placement.side) {
                ToolbarSide.Above -> {
                    actions.place(x, y)
                    arrow.place(arrowX, y + actions.height - arrowOverlap)
                }
                ToolbarSide.Below -> {
                    // The arrow last, so it opens the pill's edge on either side.
                    actions.place(x, y + arrow.height - arrowOverlap)
                    arrow.placeWithLayer(arrowX, y) { rotationZ = 180f }
                }
                ToolbarSide.Over -> actions.place(x, y)
            }
        }
    }
}

@Composable
private fun SelectionToolbarArrow() {
    Canvas(modifier = Modifier.size(SelectionToolbarArrowWidth, SelectionToolbarArrowHeight)) {
        val edge = SelectionToolbarBorder.toPx()
        val sides = Path().apply {
            moveTo(edge / 2, 0f)
            lineTo(size.width / 2f, size.height - edge)
            lineTo(size.width - edge / 2, 0f)
        }
        drawPath(sides, BeamSigningOnPaper.toolbar)
        drawPath(sides, BeamSigningOnPaper.toolbarEdge, style = Stroke(width = edge))
    }
}

/** The actions the selected element has, in the order the toolbar shows them. */
@Composable
private fun SelectionToolbarActions(
    element: SigningElement,
    session: SignDocumentSession,
    onChangeSignature: () -> Unit
) {
    val elements = session.elements
    val labels = signingElementLabels(element)
    val reach = SigningElementsReducer.resizeReach(element, session.state.currentPageAspectRatio)
    val content = element.content
    Box(modifier = Modifier.testTag(SigningSelectionToolbarTag)) {
        Surface(
            modifier = Modifier.matchParentSize().padding(SelectionToolbarInset),
            shape = RoundedCornerShape(SelectionToolbarRadius),
            color = BeamSigningOnPaper.toolbar,
            border = BorderStroke(SelectionToolbarBorder, BeamSigningOnPaper.toolbarEdge),
            shadowElevation = BeamElevation.floating,
            content = {}
        )
        Row {
            when {
                content is StampContent.Signature -> ToolbarAction(
                    icon = BeamIcons.Signature,
                    label = stringResource(R.string.signature_change_description),
                    onClick = onChangeSignature
                )
                content is StampContent.Text && content.kind != TextStampKind.Check -> ToolbarAction(
                    icon = BeamIcons.Edit,
                    label = stringResource(R.string.stamp_edit_description),
                    onClick = { elements.textDraft.onOpen(StampTextRequest.Edit(element.id)) }
                )
            }
            ToolbarAction(BeamIcons.Minus, labels.shrink, enabled = reach.canShrink) {
                elements.actions.onResize(element.id, ResizeFactor.Shrink)
            }
            ToolbarAction(BeamIcons.Add, labels.grow, enabled = reach.canGrow) {
                elements.actions.onResize(element.id, ResizeFactor.Grow)
            }
            ToolbarAction(BeamIcons.Delete, stringResource(R.string.stamp_remove_description)) {
                elements.onRemove(element.id)
            }
            ToolbarAction(
                icon = BeamIcons.Check,
                label = stringResource(R.string.fill_sign_done),
                onClick = elements.onClearSelection
            )
        }
    }
}

/** One icon action: its name for TalkBack, and on a long press for the eye. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolbarAction(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    tint: Color = BeamSigningOnPaper.onToolbar,
    onClick: () -> Unit
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState()
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = tint,
                disabledContentColor = BeamSigningOnPaper.onToolbar.copy(alpha = BeamStateAlpha.DisabledContent)
            ),
            modifier = Modifier.size(BeamUi.minTouchTarget)
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(BeamUi.iconMd))
        }
    }
}

/** The pill is drawn this far inside the actions' 48 dp targets, so it looks smaller than it is to touch. */
private val SelectionToolbarInset = BeamUi.space4

/** Fully rounded: half the drawn pill's height. */
private val SelectionToolbarRadius = BeamUi.minTouchTarget / 2 - SelectionToolbarInset
private val SelectionToolbarBorder = 1.5.dp
private val SelectionToolbarArrowWidth = BeamUi.space12
private val SelectionToolbarArrowHeight = BeamUi.space6 + SelectionToolbarBorder + BeamUi.borderHairline

/** After the page, before the host's tool bar. */
private const val SelectionToolbarTraversalIndex = 1.5f

internal const val SigningSelectionToolbarTag = "signing_selection_toolbar"
