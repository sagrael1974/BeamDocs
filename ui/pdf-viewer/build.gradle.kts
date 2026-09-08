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
}
