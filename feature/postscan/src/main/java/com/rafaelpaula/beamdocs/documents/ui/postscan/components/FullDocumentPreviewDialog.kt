package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.components.ZoomableDocumentTransformBox
import com.rafaelpaula.beamdocs.documents.ui.components.rememberDocumentPageTransformState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FullDocumentPreviewDialog(
    title: String,
    pageCount: Int,
    pageBitmap: Bitmap?,
    thumbnailUri: String?,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                TopAppBar(
                    title = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back_button)
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = onShare) {
                            Icon(
                                imageVector = BeamIcons.Share,
                                contentDescription = stringResource(R.string.post_scan_action_share)
                            )
                        }
                        IconButton(onClick = onPrint) {
                            Icon(
                                imageVector = BeamIcons.Print,
                                contentDescription = stringResource(R.string.post_scan_action_print)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color.Black.copy(alpha = 0.04f)),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        pageBitmap != null -> {
                            val transformState = rememberDocumentPageTransformState(pageBitmap)
                            val contentAspectRatio = remember(pageBitmap) {
                                pageBitmap.width.toFloat() / pageBitmap.height.toFloat()
                            }
                            ZoomableDocumentTransformBox(
                                transformState = transformState,
                                contentAspectRatio = contentAspectRatio,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(BeamUi.space16)
                            ) {
                                Image(
                                    bitmap = pageBitmap.asImageBitmap(),
                                    contentDescription = stringResource(R.string.cd_document_thumbnail),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        thumbnailUri != null -> {
                            AsyncImage(
                                model = thumbnailUri,
                                contentDescription = stringResource(R.string.cd_document_thumbnail),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(BeamUi.space16)
                            )
                        }
                        isLoading -> CircularProgressIndicator()
                        else -> Text(
                            text = stringResource(R.string.error_file_missing),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pluralStringResource(R.plurals.page_count, pageCount, pageCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
