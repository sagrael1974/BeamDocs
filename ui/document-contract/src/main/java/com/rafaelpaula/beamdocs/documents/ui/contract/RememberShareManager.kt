package com.rafaelpaula.beamdocs.documents.ui.contract

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.core.file.ShareManagerEntryPoints

@Composable
fun rememberShareManager(context: Context = LocalContext.current): ShareManager {
    val applicationContext = context.applicationContext
    return remember(applicationContext) {
        ShareManagerEntryPoints.from(applicationContext)
    }
}
