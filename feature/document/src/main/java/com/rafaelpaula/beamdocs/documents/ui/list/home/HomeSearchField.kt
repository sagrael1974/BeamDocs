package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchFocusReturn
import com.rafaelpaula.beamdocs.documents.ui.list.components.rememberSearchOpenerFocusRequester

/**
 * Start's search entry: a pill-shaped button that looks like a field and opens the same Search
 * overlay the header action opened before. It is never typed into. Its one label is its visible
 * hint, which wraps at a large font instead of being cut. Disabled (in selection) it keeps its place
 * and look and ignores taps.
 */
@Composable
internal fun HomeSearchField(
    enabled: Boolean,
    onClick: () -> Unit,
    focusReturn: SearchFocusReturn,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val focusRequester = rememberSearchOpenerFocusRequester(focusReturn)
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.inputHeight)
            .focusRequester(focusRequester)
            .testTag(DocumentListTestTags.HomeSearchField),
        shape = RoundedCornerShape(percent = 50),
        color = palette.surface,
        contentColor = palette.textSub,
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space20, vertical = BeamUi.space12),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = BeamIcons.Search,
                contentDescription = null,
                tint = palette.iconPrimary,
                modifier = Modifier.size(BeamUi.iconLg)
            )
            Text(
                text = stringResource(R.string.home_search_field_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSub
            )
        }
    }
}
