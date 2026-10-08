package com.rafaelpaula.beamdocs.architecture

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Properties

class DeviceQaInstallSafetyContractTest {
    @Test
    fun connectedTestsLeaveInstalledApplicationsAndDataOnDevice() {
        val properties = Properties().apply {
            ProductionSourceCorpus.rootDir.resolve("gradle.properties")
                .inputStream().use(::load)
        }
        assertEquals(
            "AGP connected-test cleanup must not uninstall BeamDocs from a QA device.",
            "true",
            properties.getProperty("android.injected.androidTest.leaveApksInstalledAfterRun"),
        )
    }
}
