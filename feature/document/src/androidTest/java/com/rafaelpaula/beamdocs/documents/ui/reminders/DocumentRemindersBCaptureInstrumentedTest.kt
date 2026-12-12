package com.rafaelpaula.beamdocs.documents.ui.reminders

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import java.io.File
import java.io.FileOutputStream
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Compose side of the board rule (`terminy-b`, scope AC9): Terminy at 412 dp with the board's
 * synthetic content (five due dates: one overdue, three upcoming, one later; folders Finanse,
 * Zdrowie, Auto, Dom, Gwarancje), grouped in light and dark and empty in light. The PNGs go to the
 * test app's external files directory (`terminy-b/`), are pulled into `tmp/` by the worker and never
 * enter a PR. It asserts only that the capture was written.
 */
@RunWith(AndroidJUnit4::class)
class DocumentRemindersBCaptureInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = DocumentRemindersBScene(composeRule)
    private val out get() = File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "terminy-b")
        .apply { mkdirs() }

    @After
    fun tearDown() = scene.tearDown()

    @Test
    fun groupedLightAndDarkAndEmptyLight() {
        scene.widthDp = 412
        scene.localeTag = "pl-PL"
        scene.show(
            DocumentRemindersBScene.boardItems(),
            DocumentRemindersBScene.BOARD_FOLDERS,
            DocumentRemindersBScene.boardReminders()
        )
        write("grouped_light")
        scene.update { scene.mode = ThemeMode.DARK }
        write("grouped_dark")
    }

    @Test
    fun emptyLight() {
        scene.widthDp = 412
        scene.localeTag = "pl-PL"
        scene.show(emptyList())
        write("empty_light")
    }

    private fun write(name: String) {
        val image = composeRule.onRoot().captureToImage().asAndroidBitmap()
        FileOutputStream(File(out, "$name.png")).use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
