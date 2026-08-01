package com.rafaelpaula.beamdocs.benchmark

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assume.assumeNotNull

internal const val TARGET_PACKAGE = "com.rafaelpaula.beamdocs"

private const val HOME_RECENT_CARD_TAG = "home_recent_document_card"
private const val PDF_PREVIEW_DESCRIPTION = "Miniatura dokumentu"
private const val BACK_BUTTON_DESCRIPTION = "Wstecz"
private const val WAIT_TIMEOUT_MS = 10_000L

internal fun MacrobenchmarkScope.launchBeamDocsAndWaitForHome() {
    device.executeShellCommand("am start -W -n $TARGET_PACKAGE/.MainActivity")
    device.waitForHome()
}

internal fun UiDevice.waitForHome() {
    wait(Until.hasObject(By.res(HOME_RECENT_CARD_TAG)), WAIT_TIMEOUT_MS)
}

internal fun UiDevice.openFirstHomeDocument() {
    val card = wait(Until.findObject(By.res(HOME_RECENT_CARD_TAG)), WAIT_TIMEOUT_MS)
    assumeNotNull(
        "Seed the device with at least one saved document before running the document-open benchmark.",
        card
    )
    card!!.click()
}

internal fun UiDevice.waitForFirstPdfPage() {
    val renderedPreview = wait(Until.findObject(By.desc(PDF_PREVIEW_DESCRIPTION)), WAIT_TIMEOUT_MS)
    if (renderedPreview == null) {
        wait(Until.hasObject(By.desc(BACK_BUTTON_DESCRIPTION)), WAIT_TIMEOUT_MS)
            ?: error("Document Detail did not become visible before timeout.")
    }
}
