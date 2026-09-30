package com.rafaelpaula.beamdocs.core.ui.icons.operations

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Document-operation geometry. Components supply every visual treatment. */
internal object BeamDocumentOperationIcons {
    val PdfDocument = outlineOperationIcon("BeamPdfDocument") {
        documentOutline()
        moveTo(8f, 14f); horizontalLineTo(16f)
        moveTo(8f, 17f); horizontalLineTo(14f)
    }

    val SearchableDocument = outlineOperationIcon("BeamSearchableDocument") {
        documentOutline()
        moveTo(8f, 12f); horizontalLineTo(13f)
        moveTo(8f, 15f); horizontalLineTo(12f)
        moveTo(15.5f, 16.5f); lineTo(19.5f, 20.5f)
        moveTo(15f, 13.5f); curveTo(15f, 15.16f, 13.66f, 16.5f, 12f, 16.5f)
    }

    /**
     * An arrow into a tray (2026-09-30, Rafael's pick from an A065 render). The old
     * page with an arrow inside it read as Export, which is the same page with the
     * arrow reversed.
     */
    val Import = outlineOperationIcon("BeamImport") {
        moveTo(12f, 3.5f); verticalLineTo(14f)
        moveTo(8f, 10f); lineTo(12f, 14f); lineTo(16f, 10f)
        moveTo(4.5f, 14.5f); verticalLineTo(19.5f); horizontalLineTo(19.5f); verticalLineTo(14.5f)
    }

    val Export = outlineOperationIcon("BeamExport") {
        documentOutline()
        moveTo(12f, 12f); verticalLineTo(2.5f)
        moveTo(8.5f, 6f); lineTo(12f, 2.5f); lineTo(15.5f, 6f)
    }

    val Share = outlineOperationIcon("BeamShare") {
        moveTo(8.5f, 12f); lineTo(15.5f, 8f)
        moveTo(8.5f, 12f); lineTo(15.5f, 16f)
        circle(6f, 12f, 2f)
        circle(17.5f, 7f, 2f)
        circle(17.5f, 17f, 2f)
    }

    val Print = outlineOperationIcon("BeamPrint") {
        moveTo(7f, 8f); verticalLineTo(3.5f); horizontalLineTo(17f); verticalLineTo(8f)
        moveTo(6f, 18f); horizontalLineTo(4.5f); verticalLineTo(10f); curveTo(4.5f, 8.9f, 5.4f, 8f, 6.5f, 8f); horizontalLineTo(17.5f); curveTo(18.6f, 8f, 19.5f, 8.9f, 19.5f, 10f); verticalLineTo(18f); horizontalLineTo(17f)
        moveTo(7f, 14f); horizontalLineTo(17f); verticalLineTo(20.5f); horizontalLineTo(7f); close()
        moveTo(16.5f, 11.5f); horizontalLineTo(17f)
    }

    val Edit = outlineOperationIcon("BeamEdit") {
        moveTo(5f, 19f); lineTo(5.7f, 15.3f); lineTo(15.8f, 5.2f); curveTo(16.6f, 4.4f, 17.9f, 4.4f, 18.7f, 5.2f); lineTo(19f, 5.5f); curveTo(19.8f, 6.3f, 19.8f, 7.6f, 19f, 8.4f); lineTo(8.9f, 18.5f); close()
        moveTo(14.5f, 6.5f); lineTo(17.7f, 9.7f)
    }

    val Delete = outlineOperationIcon("BeamDelete") {
        moveTo(5f, 7f); horizontalLineTo(19f)
        moveTo(9f, 7f); verticalLineTo(4.5f); horizontalLineTo(15f); verticalLineTo(7f)
        moveTo(7f, 7f); lineTo(7.8f, 20f); horizontalLineTo(16.2f); lineTo(17f, 7f)
        moveTo(10f, 10.5f); verticalLineTo(16.5f)
        moveTo(14f, 10.5f); verticalLineTo(16.5f)
    }

    val Signature = outlineOperationIcon("BeamSignature") {
        moveTo(4f, 17.5f); curveTo(6f, 14.5f, 7f, 11f, 8.8f, 11f); curveTo(10.8f, 11f, 8.8f, 17f, 11f, 17f); curveTo(12.9f, 17f, 14.3f, 12.5f, 16f, 12.5f); curveTo(17.5f, 12.5f, 16.7f, 16f, 18.3f, 16f); curveTo(19f, 16f, 19.6f, 15.6f, 20f, 15f)
        moveTo(4f, 20f); horizontalLineTo(20f)
    }

    val Ocr = outlineOperationIcon("BeamOcr") {
        documentOutline()
        moveTo(8f, 12f); horizontalLineTo(15.5f)
        moveTo(8f, 15f); horizontalLineTo(15.5f)
        moveTo(8f, 18f); horizontalLineTo(12f)
        moveTo(16.5f, 16.5f); lineTo(19.5f, 19.5f)
        moveTo(16f, 13.5f); curveTo(16f, 15.16f, 14.66f, 16.5f, 13f, 16.5f)
    }
}

private fun PathBuilder.documentOutline() {
    moveTo(6f, 3.5f); horizontalLineTo(14f); lineTo(18f, 7.5f); verticalLineTo(20.5f); horizontalLineTo(6f); close()
    moveTo(14f, 3.5f); verticalLineTo(7.5f); horizontalLineTo(18f)
}

private fun PathBuilder.circle(x: Float, y: Float, radius: Float) {
    moveTo(x + radius, y)
    curveTo(x + radius, y + 1.1f, x + 1.1f, y + radius, x, y + radius)
    curveTo(x - 1.1f, y + radius, x - radius, y + 1.1f, x - radius, y)
    curveTo(x - radius, y - 1.1f, x - 1.1f, y - radius, x, y - radius)
    curveTo(x + 1.1f, y - radius, x + radius, y - 1.1f, x + radius, y)
    close()
}

private fun outlineOperationIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()
