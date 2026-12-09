package com.rafaelpaula.beamdocs.core.ui.icons.organization

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The ten folder-topic glyphs of S3-B3a2 (`BeamDocs_Project_Memory.md` -> Foldery, word table):
 * outline on the 24 grid with the stroke, caps and joins of the other organization icons. They are
 * drawn for 18 dp inside the 36 dp folder squircle, so each keeps to a few strokes and no detail
 * finer than one stroke gap.
 */
internal object BeamFolderGlyphIcons {
    /** Paper with a torn bottom edge and two lines (invoices and receipts). */
    val Receipt = glyphIcon("BeamReceipt", "M6 3h12v18l-3-2-3 2-3-2-3 2z", "M9 8h6M9 12h6")

    /** Page with a folded corner and one signature wave (contracts). */
    val Contract = glyphIcon("BeamContract", "M6 3h8l4 4v14H6z", "M14 3v4h4", "M8.5 16c1.5-3 2.5-3 3.5 0s2 3 3.5 0")

    /** A diagonal between two open circles (taxes). */
    val Percent = glyphIcon(
        "BeamPercent",
        "M17.5 6.5l-11 11",
        "M5 7.5a2.5 2.5 0 105 0 2.5 2.5 0 10-5 0z",
        "M14 16.5a2.5 2.5 0 105 0 2.5 2.5 0 10-5 0z"
    )

    /** Outline heart (health, medical). */
    val Heart = glyphIcon("BeamHeart", "M12 20s-7-4.5-7-10a4 4 0 017-2.6A4 4 0 0119 10c0 5.5-7 10-7 10z")

    /** Wallet with a flap and a clasp (bank, finance). */
    val Wallet = glyphIcon("BeamWallet", "M4 7h14a2 2 0 012 2v9a2 2 0 01-2 2H6a2 2 0 01-2-2zM4 7l11-3v3", "M15 13.5h2")

    /** Umbrella with a hooked handle (insurance). */
    val Umbrella = glyphIcon("BeamUmbrella", "M3 12a9 9 0 0118 0z", "M12 12v6a2 2 0 01-4 0")

    /** Closed envelope with its flap (official letters). */
    val Envelope = glyphIcon(
        "BeamEnvelope",
        "M5 6h14a1.5 1.5 0 011.5 1.5v9a1.5 1.5 0 01-1.5 1.5H5a1.5 1.5 0 01-1.5-1.5v-9A1.5 1.5 0 015 6z",
        "M4 7.5l8 6 8-6"
    )

    /** Car seen from the front: roof, body, lights (car). */
    val Car = glyphIcon("BeamCar", "M5 16v-5l2-5h10l2 5v5", "M3 16h18v3H3z", "M7.5 13h1M15.5 13h1")

    /** Briefcase with a handle and a belt line (work). */
    val Briefcase = glyphIcon(
        "BeamBriefcase",
        "M5 8h14a1.5 1.5 0 011.5 1.5v8a1.5 1.5 0 01-1.5 1.5H5a1.5 1.5 0 01-1.5-1.5v-8A1.5 1.5 0 015 8z",
        "M9 8V6a1 1 0 011-1h4a1 1 0 011 1v2",
        "M3.5 13h17"
    )

    /** Shield with a check mark (warranties). */
    val ShieldCheck = glyphIcon("BeamShieldCheck", "M12 3l7 3v6c0 4.5-3 7.5-7 9-4-1.5-7-4.5-7-9V6z", "M9 12l2 2 4-4")
}

private fun glyphIcon(name: String, vararg pathData: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        pathData.forEach { data ->
            addPath(
                pathData = addPathNodes(data),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = InactiveStroke,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }
    }.build()

/** The stroke of the organization icons (`BeamOrganizationIcons`). */
private const val InactiveStroke = 1.8f
