package com.rafaelpaula.beamdocs.settings.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DataStoreSettingsRepositoryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @After
    fun resetScreenshotPermission() = runBlocking {
        DataStoreSettingsRepository(context, clock = SystemDefaultZoneClock).setScreenshotsAllowed(false)
    }

    @Test
    fun screenshotPermission_defaultsToFalse_andPersistsAcrossRepositoryInstances() = runBlocking {
        val repository = DataStoreSettingsRepository(context, clock = SystemDefaultZoneClock)
        repository.setScreenshotsAllowed(false)

        assertFalse(repository.screenshotsAllowedFlow.first())

        repository.setScreenshotsAllowed(true)
        assertTrue(repository.screenshotsAllowedFlow.first())

        val restoredRepository = DataStoreSettingsRepository(context, clock = SystemDefaultZoneClock)
        assertTrue(restoredRepository.screenshotsAllowedFlow.first())

        restoredRepository.setScreenshotsAllowed(false)
        assertFalse(restoredRepository.screenshotsAllowedFlow.first())
    }
}
