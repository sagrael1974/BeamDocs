package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags

/** The bento's taps; [interactive] is false in selection, where every tile is shown without an action. */
internal class HomeBentoActions(
    val interactive: Boolean,
    val onLatestScanClick: (HomeLatestScan) -> Unit,
    val onDueDatesClick: () -> Unit,
    val onUnfiledClick: () -> Unit
)

/**
 * Start's bento under the fixed header (step 2 slice 2.2): `Ostatni skan` beside `Terminy` and
 * `Na tym telefonie`, then the full-width `bez folderu` row. [homeBentoPlan] decides which tiles show
 * and whether there are two columns; the heights are minimums, so a large font grows a tile instead
 * of cutting its label.
 */
@Composable
internal fun HomeBento(
    data: HomeBentoData,
    actions: HomeBentoActions,
    modifier: Modifier = Modifier
) {
    val plan = homeBentoPlan(data, LocalDensity.current.fontScale)
    if (plan.isEmpty) return
    Column(
        modifier = modifier.fillMaxWidth().testTag(DocumentListTestTags.HomeBento),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space10)
    ) {
        if (plan.lead != null) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space10)
            ) {
                HomeBentoTileContent(
                    tile = plan.lead,
                    data = data,
                    actions = actions,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = HomeBentoTileMinHeight * 2 + BeamUi.space10)
                )
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space10)
                ) {
                    plan.stack.forEach { tile ->
                        HomeBentoTileContent(
                            tile = tile,
                            data = data,
                            actions = actions,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .heightIn(min = HomeBentoTileMinHeight)
                        )
                    }
                }
            }
        } else {
            plan.stack.forEach { tile ->
                HomeBentoTileContent(
                    tile = tile,
                    data = data,
                    actions = actions,
                    modifier = Modifier.fillMaxWidth().heightIn(min = HomeBentoTileMinHeight)
                )
            }
        }
        if (plan.showUnfiled) {
            UnfiledTile(
                count = data.unfiledCount,
                onClick = actions.onUnfiledClick.takeIf { actions.interactive }
            )
        }
    }
}

@Composable
private fun HomeBentoTileContent(
    tile: HomeBentoTile,
    data: HomeBentoData,
    actions: HomeBentoActions,
    modifier: Modifier
) {
    when (tile) {
        HomeBentoTile.LastScan -> data.latestScan?.let { scan ->
            LastScanTile(
                scan = scan,
                onClick = { actions.onLatestScanClick(scan) }.takeIf { actions.interactive },
                modifier = modifier
            )
        }
        HomeBentoTile.DueDates -> data.dueDates?.let { summary ->
            DueDatesTile(
                summary = summary,
                onClick = actions.onDueDatesClick.takeIf { actions.interactive },
                modifier = modifier
            )
        }
        HomeBentoTile.OnThisPhone -> OnThisPhoneTile(count = data.documentCount, modifier = modifier)
    }
}
