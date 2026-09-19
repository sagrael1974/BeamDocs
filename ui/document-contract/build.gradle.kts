plugins {
    id("beamdocs.android.compose.library")
}

android {
    namespace = "com.rafaelpaula.beamdocs.ui.documentcontract"
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:storage"))
    implementation(project(":core:ui"))
    implementation(project(":domain:documents"))
    implementation(project(":domain:folders"))
    implementation(project(":domain:ocr"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.coroutines.core)

    testImplementation(libs.junit)

    // The selection bar's More sheet is a separate window with its own Back handling; only a real
    // composition shows that it closes before delete runs and that Back leaves the selection alone.
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.ui.test.junit4)
    androidTestImplementation(libs.androidx.activity.compose)
    androidTestImplementation(libs.androidx.espresso.core)
    debugImplementation(libs.androidx.ui.test.manifest)
}
