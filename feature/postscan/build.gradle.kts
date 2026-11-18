plugins {
    id("beamdocs.android.compose.library")
    id("beamdocs.android.hilt")
}

android {
    namespace = "com.rafaelpaula.beamdocs.feature.postscan"
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:platform"))
    implementation(project(":core:privacy"))
    implementation(project(":core:storage"))
    implementation(project(":core:ui"))
    implementation(project(":domain:documents"))
    implementation(project(":domain:folders"))
    implementation(project(":domain:ocr"))
    implementation(project(":ui:document-contract"))
    implementation(project(":ui:pdf-viewer"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.hilt.lifecycle.viewmodel.compose)
    implementation(libs.coroutines.android)
    implementation(libs.coil.compose)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.timber)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    debugImplementation(libs.androidx.ui.test.manifest)
}
