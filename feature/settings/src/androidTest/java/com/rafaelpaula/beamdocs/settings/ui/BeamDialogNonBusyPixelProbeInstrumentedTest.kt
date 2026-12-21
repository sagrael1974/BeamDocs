package com.rafaelpaula.beamdocs.settings.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.components.BeamDestructiveConfirmDialog
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialog
import com.rafaelpaula.beamdocs.core.ui.components.BeamDialogAction
import java.io.File
import java.nio.ByteBuffer
import java.security.MessageDigest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * B3-AC6 probe: renders three non-busy dialogs (a `BeamDialog` with a message and an enabled
 * confirm, one with a disabled confirm, a `BeamDestructiveConfirmDialog`) and logs the SHA-256 of
 * each dialog window's pixels. It asserts nothing by itself: the same class runs against the
 * dialog files of `origin/main` and of the branch on one emulator, and the hashes are compared.
 * It uses only API both have, so it compiles on either.
 */
@RunWith(AndroidJUnit4::class)
class BeamDialogNonBusyPixelProbeInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun logsThePixelHashOfEachNonBusyDialog() {
        var shown by mutableIntStateOf(0)
        composeRule.setContent {
            SettingsTestScene {
                when (shown) {
                    0 -> BeamDialog(
                        title = "Probe title",
                        onDismissRequest = {},
                        message = "Probe message for a dialog with an enabled confirm.",
                        confirm = BeamDialogAction(label = "Confirm", onClick = {})
                    )
                    1 -> BeamDialog(
                        title = "Probe title",
                        onDismissRequest = {},
                        message = "Probe message for a dialog with a disabled confirm.",
                        confirm = BeamDialogAction(label = "Confirm", onClick = {}, enabled = false)
                    )
                    else -> BeamDestructiveConfirmDialog(
                        title = "Probe delete",
                        message = "Probe message for a destructive dialog.",
                        confirmLabel = "Delete",
                        onConfirm = {},
                        onDismiss = {}
                    )
                }
            }
        }
        listOf("enabled", "disabled", "destructive").forEachIndexed { index, name ->
            composeRule.runOnIdle { shown = index }
            composeRule.waitForIdle()
            val bitmap = composeRule.onNode(isDialog()).captureToImage().asAndroidBitmap()
            val buffer = ByteBuffer.allocate(bitmap.byteCount).also(bitmap::copyPixelsToBuffer)
            val hash = MessageDigest.getInstance("SHA-256").digest(buffer.array()).joinToString("") { "%02x".format(it) }
            val directory = File(composeRule.activity.getExternalFilesDir(null), "b3probe").apply { mkdirs() }
            File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Log.i(TAG, "RESULT $name ${bitmap.width}x${bitmap.height} sha256=$hash")
        }
    }

    private companion object {
        const val TAG = "B3PixelProbe"
    }
}
