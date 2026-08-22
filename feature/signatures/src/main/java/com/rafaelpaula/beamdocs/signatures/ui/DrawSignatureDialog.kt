package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.signatures.domain.model.DrawnSignature
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureInkColor
import com.rafaelpaula.beamdocs.signatures.domain.model.SignatureStroke
import com.rafaelpaula.beamdocs.signatures.domain.model.StrokePoint

/** One captured sample, in canvas pixels — normalized to 0..1 only when confirmed. */
private data class RawPoint(val x: Float, val y: Float, val pressure: Float, val t: Long)

private val InkBlack = Color(0xFF1A1A1A)
private val InkBlue = Color(0xFF1B3A8F)

// The drawing area is always a white "sheet of paper" regardless of theme — ink must
// stay visible in dark mode, and the signature ultimately lands on a white PDF.
private val PaperColor = Color(0xFFFFFFFF)
private val PaperGuide = Color(0x33101010)
private val PaperHint = Color(0xFF707070)

private fun SignatureInkColor.toColor(): Color = when (this) {
    SignatureInkColor.Black -> InkBlack
    SignatureInkColor.Blue -> InkBlue
}

/**
 * Full-screen signature drawing surface. Captures vector strokes (with pressure and a
 * timestamp for velocity), rejects finger touches while a stylus is active, and hands
 * back a resolution-independent [DrawnSignature] — never a screen grab.
 */
@Composable
fun DrawSignatureDialog(
    onDismiss: () -> Unit,
    onConfirm: (DrawnSignature) -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val palette = BeamColors.current
        val committed = remember { mutableStateListOf<List<RawPoint>>() }
        val live = remember { mutableStateListOf<RawPoint>() }
        var inkColor by remember { mutableStateOf(SignatureInkColor.Black) }
        var canvasSize by remember { mutableStateOf(IntSize.Zero) }

        val hasInk = committed.isNotEmpty() || live.isNotEmpty()

        Surface(color = palette.bg, modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                DrawSignatureTopBar(
                    canUndo = hasInk,
                    onClose = onDismiss,
                    onUndo = {
                        when {
                            live.isNotEmpty() -> live.clear()
                            committed.isNotEmpty() -> committed.removeAt(committed.lastIndex)
                        }
                    },
                    onClear = {
                        live.clear()
                        committed.clear()
                    }
                )

                DrawingCanvas(
                    committed = committed,
                    live = live,
                    inkColor = inkColor.toColor(),
                    onSizeChanged = { canvasSize = it },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12)
                )

                DrawSignatureControls(
                    inkColor = inkColor,
                    onInkColor = { inkColor = it },
                    canSave = hasInk && canvasSize.width > 0 && canvasSize.height > 0,
                    onCancel = onDismiss,
                    onSave = {
                        val drawn = buildDrawnSignature(committed, live, canvasSize, inkColor)
                        if (drawn != null) onConfirm(drawn) else onDismiss()
                    }
                )
            }
        }
    }
}

@Composable
private fun DrawSignatureTopBar(
    canUndo: Boolean,
    onClose: () -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit
) {
    val palette = BeamColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = BeamUi.space8, vertical = BeamUi.space8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) {
            Icon(BeamIcons.Close, contentDescription = stringResource(R.string.cancel), tint = palette.text)
        }
        Text(
            text = stringResource(R.string.draw_signature_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.text,
            modifier = Modifier
                .weight(1f)
                .padding(start = BeamUi.space8)
        )
        IconButton(onClick = onUndo, enabled = canUndo) {
            Icon(BeamIcons.Back, contentDescription = stringResource(R.string.draw_signature_undo))
        }
        IconButton(onClick = onClear, enabled = canUndo) {
            Icon(BeamIcons.Delete, contentDescription = stringResource(R.string.draw_signature_clear))
        }
    }
}

@Composable
private fun DrawingCanvas(
    committed: SnapshotStateList<List<RawPoint>>,
    live: SnapshotStateList<RawPoint>,
    inkColor: Color,
    onSizeChanged: (IntSize) -> Unit,
    modifier: Modifier = Modifier
) {
    val areaDescription = stringResource(R.string.cd_draw_signature_area)

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(BeamRadius.md))
            .background(PaperColor)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = areaDescription }
                .onSizeChanged(onSizeChanged)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val changes = event.changes
                            val stylusActive = changes.any { it.type == PointerType.Stylus && it.pressed }
                            // Palm rejection: once a stylus is down, ignore finger input.
                            val primary = if (stylusActive) {
                                changes.firstOrNull { it.type == PointerType.Stylus }
                            } else {
                                changes.firstOrNull()
                            }
                            if (primary != null) {
                                if (primary.pressed) {
                                    val w = this.size.width.toFloat().coerceAtLeast(1f)
                                    val h = this.size.height.toFloat().coerceAtLeast(1f)
                                    val x = primary.position.x.coerceIn(0f, w)
                                    val y = primary.position.y.coerceIn(0f, h)
                                    val pressure = primary.pressure.takeIf { it > 0f } ?: 1f
                                    live.add(RawPoint(x, y, pressure, primary.uptimeMillis))
                                } else if (live.isNotEmpty()) {
                                    committed.add(live.toList())
                                    live.clear()
                                }
                            }
                            changes.forEach { it.consume() }
                        }
                    }
                }
        ) {
            val strokeWidth = this.size.width * 0.012f
            val paintStroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            committed.forEach { drawSmoothStroke(it, inkColor, paintStroke) }
            if (live.isNotEmpty()) drawSmoothStroke(live, inkColor, paintStroke)

            // Baseline + start marker (paper-form convention).
            val baselineY = this.size.height * 0.72f
            drawLine(
                color = PaperGuide,
                start = Offset(this.size.width * 0.06f, baselineY),
                end = Offset(this.size.width * 0.94f, baselineY),
                strokeWidth = 2f
            )
        }

        if (committed.isEmpty() && live.isEmpty()) {
            Text(
                text = stringResource(R.string.draw_signature_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = PaperHint,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(BeamUi.space16)
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSmoothStroke(
    points: List<RawPoint>,
    color: Color,
    stroke: Stroke
) {
    if (points.isEmpty()) return
    if (points.size == 1) {
        drawCircle(color, radius = stroke.width / 2f, center = Offset(points[0].x, points[0].y))
        return
    }
    val path = Path()
    path.moveTo(points[0].x, points[0].y)
    // Quadratic through midpoints (same smoothing scheme as the final renderer).
    for (i in 1 until points.size - 1) {
        val midX = (points[i].x + points[i + 1].x) / 2f
        val midY = (points[i].y + points[i + 1].y) / 2f
        path.quadraticTo(points[i].x, points[i].y, midX, midY)
    }
    val last = points.last()
    path.lineTo(last.x, last.y)
    drawPath(path, color = color, style = stroke)
}

@Composable
private fun DrawSignatureControls(
    inkColor: SignatureInkColor,
    onInkColor: (SignatureInkColor) -> Unit,
    canSave: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InkSwatch(
                color = InkBlack,
                label = stringResource(R.string.draw_signature_color_black),
                selected = inkColor == SignatureInkColor.Black,
                onClick = { onInkColor(SignatureInkColor.Black) }
            )
            Spacer(Modifier.width(BeamUi.space12))
            InkSwatch(
                color = InkBlue,
                label = stringResource(R.string.draw_signature_color_blue),
                selected = inkColor == SignatureInkColor.Blue,
                onClick = { onInkColor(SignatureInkColor.Blue) }
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = BeamUi.minTouchTarget),
                shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
            ) {
                Text(stringResource(R.string.cancel))
            }
            Button(
                onClick = onSave,
                enabled = canSave,
                modifier = Modifier
                    .weight(2f)
                    .heightIn(min = BeamUi.minTouchTarget),
                shape = RoundedCornerShape(BeamUi.dialogButtonRadius)
            ) {
                Icon(BeamIcons.Check, contentDescription = null, modifier = Modifier.size(BeamUi.signatureActionIconSize))
                Spacer(Modifier.width(BeamUi.space8))
                Text(stringResource(R.string.draw_signature_save))
            }
        }
    }
}

@Composable
private fun InkSwatch(
    color: Color,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(BeamRadius.sm))
            .background(if (selected) palette.actionDefaultContainer else Color.Transparent)
            .selectable(selected = selected, onClick = onClick)
            .heightIn(min = BeamUi.minTouchTarget)
            .padding(horizontal = BeamUi.space12)
    ) {
        Box(
            modifier = Modifier
                .size(BeamUi.iconSm)
                .clip(CircleShape)
                .background(color)
                .border(BeamUi.borderThin, palette.textSub.copy(alpha = 0.6f), CircleShape)
        )
        Spacer(Modifier.width(BeamUi.space8))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = palette.text
        )
        if (selected) {
            Spacer(Modifier.width(BeamUi.space8))
            Icon(
                BeamIcons.Check,
                contentDescription = null,
                tint = palette.secondary,
                modifier = Modifier.size(BeamUi.iconSm)
            )
        }
    }
}

private fun buildDrawnSignature(
    committed: List<List<RawPoint>>,
    live: List<RawPoint>,
    canvasSize: IntSize,
    inkColor: SignatureInkColor
): DrawnSignature? {
    if (canvasSize.width <= 0 || canvasSize.height <= 0) return null
    val all = if (live.isEmpty()) committed else committed + listOf(live)
    val w = canvasSize.width.toFloat()
    val h = canvasSize.height.toFloat()
    val strokes = all.mapNotNull { raw ->
        if (raw.isEmpty()) return@mapNotNull null
        SignatureStroke(
            raw.map { p -> StrokePoint(x = p.x / w, y = p.y / h, pressure = p.pressure, timestampMs = p.t) }
        )
    }
    if (strokes.isEmpty()) return null
    return DrawnSignature(strokes = strokes, aspectRatio = w / h, inkColor = inkColor)
}
