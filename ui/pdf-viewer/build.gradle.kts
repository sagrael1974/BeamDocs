plugins {
    id("beamdocs.android.compose.library")
}

android {
    namespace = "com.rafaelpaula.beamdocs.ui.pdfviewer"
}

dependencies {
    implementation(project(":core:storage"))
    implementation(project(":core:ui"))
    implementation(project(":ui:document-contract"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.coil.compose)
    implementation(libs.coroutines.core)

    testImplementation(libs.junit)

    // The pager's reaction to a page that arrives after it has composed is only visible in a real
    // composition; a unit test on the host's state sees the same state either way.
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.test.manifest)
}
