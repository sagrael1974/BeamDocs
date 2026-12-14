package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.detail.DetailTopBarTraversalIndex

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DocumentDetailTopBar(
    title: String,
    detailChromeVisible: Boolean,
    detailChromeAlpha: Float,
    onBack: () -> Unit,
    backLabel: String = stringResource(R.string.cd_back_button),
    onTitleClick: (() -> Unit)? = null
) {
    val palette = postScanPalette()
    CenterAlignedTopAppBar(
        modifier = Modifier
            .alpha(detailChromeAlpha)
            .then(
                if (detailChromeVisible) {
                    Modifier.semantics {
                        isTraversalGroup = true
                        traversalIndex = DetailTopBarTraversalIndex
                    }
                } else {
                    Modifier.clearAndSetSemantics { }
                }
            ),
        title = {
            DocumentDetailTitle(
                title = title,
                onClick = onTitleClick.takeIf { detailChromeVisible }
            )
        },
        navigationIcon = {
            IconButton(
                enabled = detailChromeVisible,
                onClick = onBack
            ) {
                Icon(
                    BeamIcons.Back,
                    contentDescription = backLabel
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = palette.bg,
            navigationIconContentColor = palette.text
        )
    )
}

/**
 * The document's name on one line, shortened in the middle. With [onClick] the
 * name is the rename entry: the minimum touch height is the tap target, the look is
 * unchanged and TalkBack announces it as a button that renames.
 */
@Composable
private fun DocumentDetailTitle(title: String, onClick: (() -> Unit)?) {
    val renameLabel = stringResource(R.string.rename)
    Text(
        text = title,
        maxLines = 1,
        overflow = TextOverflow.MiddleEllipsis,
        style = MaterialTheme.typography.titleSmall,
        modifier = if (onClick != null) {
            Modifier
                .heightIn(min = BeamUi.minTouchTarget)
                .clickable(onClickLabel = renameLabel, role = Role.Button, onClick = onClick)
                .wrapContentHeight(Alignment.CenterVertically)
        } else {
            Modifier
        }
    )
}
