plugins {
    id("beamdocs.android.compose.library")
    id("beamdocs.android.hilt")
    id("beamdocs.repository.scanning.tests")
}

android {
    namespace = "com.rafaelpaula.beamdocs.feature.settings"
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:navigation-contract"))
    implementation(project(":core:platform"))
    implementation(project(":core:privacy"))
    implementation(project(":core:scanner"))
    implementation(project(":core:settings"))
    implementation(project(":core:ui"))
    implementation(project(":domain:documents"))
    implementation(project(":domain:backup"))
    implementation(project(":domain:signatures"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.coil.compose)
    implementation(libs.coroutines.android)
    implementation(libs.hilt.lifecycle.viewmodel.compose)

    testImplementation(testFixtures(project(":core:scanner")))
    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.coroutines.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.ui.test.junit4)
    androidTestImplementation(libs.androidx.navigation.compose)
    androidTestImplementation(libs.androidx.espresso.core)
    debugImplementation(libs.androidx.ui.test.manifest)
}
