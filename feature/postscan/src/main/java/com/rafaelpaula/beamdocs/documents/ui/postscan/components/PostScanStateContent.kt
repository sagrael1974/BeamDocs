package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import kotlinx.coroutines.delay

private const val POST_SCAN_LOADING_SPINNER_DELAY_MILLIS = 350L

@Composable
internal fun LoadingContent() {
    var showSpinner by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(POST_SCAN_LOADING_SPINNER_DELAY_MILLIS)
        showSpinner = true
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (showSpinner) {
            CircularProgressIndicator()
        }
    }
}

@Composable
internal fun ErrorContent(message: String) {
    Box(Modifier.fillMaxSize().padding(BeamUi.space32), contentAlignment = Alignment.Center) {
        Text(message, color = MaterialTheme.colorScheme.error)
    }
}
