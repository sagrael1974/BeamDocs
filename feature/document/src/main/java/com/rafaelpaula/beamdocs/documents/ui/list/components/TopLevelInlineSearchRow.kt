package com.rafaelpaula.beamdocs.documents.ui.list.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSearchFieldColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.beamSearchFieldStyle
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags

/**
 * The one search field of the document and folder surfaces.
 *
 * The close arrow gives up focus, then runs the host's one close (collapse, clear the query,
 * focus back to the opener after a key close) - the same close Back and ESC run once the
 * keyboard is down ([inlineSearchBackStep]). The clear button only empties
 * the text and keeps the field open and focused. The height is a minimum, not a fixed
 * value, so the text and its padding can grow at a large font scale.
 */
@Composable
internal fun TopLevelInlineSearchRow(
    query: String,
    placeholder: String,
    openRequestVersion: Int,
    onQueryChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = beamSearchFieldStyle()
    val colors = style.colors
    val geometry = style.geometry
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val fieldInteractionSource = remember { MutableInteractionSource() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(openRequestVersion) {
        if (openRequestVersion > 0) {
            focusRequester.requestFocus()
        }
    }
    val shape = geometry.shape
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = geometry.minHeight)
            .clip(shape)
            .background(colors.container)
            .border(
                width = if (focused) geometry.focusedBorder else geometry.border,
                color = if (focused) colors.focusedBorder else colors.border,
                shape = shape
            )
            .clickable(
                interactionSource = fieldInteractionSource,
                indication = null,
                onClick = { focusRequester.requestFocus() }
            )
            .testTag(DocumentListTestTags.SearchField)
            .padding(start = geometry.startPadding, end = geometry.endPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SearchFieldIconButton(
            icon = BeamIcons.Back,
            contentDescription = stringResource(R.string.cd_search_close),
            tint = colors.icon,
            iconSize = geometry.backIcon,
            onClick = {
                focusManager.clearFocus()
                onClose()
            }
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = BeamUi.space4, vertical = BeamUi.space8)
                .focusRequester(focusRequester)
                .onFocusChanged {
                    focused = it.isFocused
                    onFocusChanged(it.isFocused)
                }
                .semantics {
                    contentDescription = placeholder
                },
            singleLine = true,
            textStyle = style.text.copy(color = colors.text),
            cursorBrush = SolidColor(colors.cursor),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            decorationBox = { innerTextField ->
                SearchFieldDecoration(
                    query = query,
                    placeholder = placeholder,
                    colors = colors,
                    textStyle = style.text,
                    innerTextField = innerTextField
                )
            }
        )
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn(animationSpec = BeamMotion.fast()),
            exit = fadeOut(animationSpec = BeamMotion.fast())
        ) {
            SearchFieldIconButton(
                icon = BeamIcons.Close,
                contentDescription = stringResource(R.string.cd_search_clear),
                tint = colors.icon,
                circle = colors.clearCircle,
                onClick = {
                    onQueryChange("")
                    focusRequester.requestFocus()
                }
            )
        }
    }
}

@Composable
private fun SearchFieldDecoration(
    query: String,
    placeholder: String,
    colors: BeamSearchFieldColors,
    textStyle: TextStyle,
    innerTextField: @Composable () -> Unit
) {
    Box(contentAlignment = Alignment.CenterStart) {
        if (query.isEmpty()) {
            // Two lines, so a long placeholder wraps at a large font scale instead of losing its end.
            Text(
                text = placeholder,
                style = textStyle,
                color = colors.placeholder,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        innerTextField()
    }
}

@Composable
private fun SearchFieldIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    circle: Color? = null,
    iconSize: Dp = BeamUi.iconMd,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(BeamUi.minTouchTarget)
    ) {
        // Redesign B only: the clear X is 14 dp inside a visible 28 dp circle, light and dark (Szukaj in B); QP passes no
        // circle and draws the bare X. The target stays 48 dp.
        if (circle != null) {
            Box(
                modifier = Modifier
                    .size(BeamUi.searchClearCircle)
                    .background(circle, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(BeamUi.searchClearIcon)
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
