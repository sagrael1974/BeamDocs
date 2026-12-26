package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDialogTokens
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The one modal sheet in BeamDocs.
 *
 * A bottom sheet is a single semantic panel, so it must not differ by feature.
 * Before this owner existed the app had three different sheet backgrounds and
 * two different drag handles, because each call site repeated the contract by
 * hand and a few call sites simply left it to Material's defaults. Ink, corner
 * radius and handle now live here and the background is the dialogs' container
 * ([BeamDialogTokens.container]); the call site brings its dismissal, its state
 * and its content.
 *
 * `ModalBottomSheet` is not called anywhere else in production - a guard test
 * pins that, so a new sheet cannot reintroduce a fourth appearance.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeamBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = BeamColors.current
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        dragHandle = { BeamBottomSheetDragHandle() },
        shape = RoundedCornerShape(
            topStart = BeamUi.sheetTopRadius,
            topEnd = BeamUi.sheetTopRadius
        ),
        containerColor = BeamDialogTokens.container,
        contentColor = palette.text,
        content = content
    )
}
