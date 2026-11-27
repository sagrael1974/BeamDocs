package com.rafaelpaula.beamdocs.signatures.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampKind
import kotlin.math.roundToInt

/** What TalkBack says about one element on the page and calls its drag-free actions. */
internal data class SigningElementLabels(
    val description: String,
    val select: String,
    val moveUp: String,
    val moveDown: String,
    val moveLeft: String,
    val moveRight: String,
    val grow: String,
    val shrink: String
)

/**
 * The page number TalkBack reads for [this] element: the page as Fill shows it. The editor holds
 * display page indices (page tools K2), so after a reorder this is not the source page.
 */
internal val SigningElement.spokenPageNumber: Int
    get() = placement.pageIndex + 1

/**
 * The signature keeps the words it always had; a text or date element is read out with
 * its content, which is on the page anyway, and the check mark by its name.
 */
@Composable
internal fun signingElementLabels(element: SigningElement): SigningElementLabels {
    val placement = element.placement
    val page = element.spokenPageNumber
    val x = (placement.xPercent * 100).roundToInt()
    val y = (placement.yPercent * 100).roundToInt()
    val select = stringResource(R.string.stamp_select)
    return when (val content = element.content) {
        is StampContent.Signature -> SigningElementLabels(
            description = stringResource(R.string.signature_overlay_state, page, x, y),
            select = select,
            moveUp = stringResource(R.string.signature_nudge_up),
            moveDown = stringResource(R.string.signature_nudge_down),
            moveLeft = stringResource(R.string.signature_nudge_left),
            moveRight = stringResource(R.string.signature_nudge_right),
            grow = stringResource(R.string.signature_grow),
            shrink = stringResource(R.string.signature_shrink)
        )
        is StampContent.Text -> SigningElementLabels(
            description = when (content.kind) {
                TextStampKind.Text -> stringResource(R.string.stamp_overlay_text, content.text, page, x, y)
                TextStampKind.Date -> stringResource(R.string.stamp_overlay_date, content.text, page, x, y)
                TextStampKind.Check -> stringResource(
                    R.string.stamp_overlay_check,
                    stringResource(R.string.stamp_menu_check),
                    page,
                    x,
                    y
                )
            },
            select = select,
            moveUp = stringResource(R.string.stamp_nudge_up),
            moveDown = stringResource(R.string.stamp_nudge_down),
            moveLeft = stringResource(R.string.stamp_nudge_left),
            moveRight = stringResource(R.string.stamp_nudge_right),
            grow = stringResource(R.string.stamp_grow),
            shrink = stringResource(R.string.stamp_shrink)
        )
    }
}
