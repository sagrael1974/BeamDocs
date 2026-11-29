plugins {
    id("beamdocs.android.compose.library")
    id("beamdocs.repository.scanning.tests")
}

android {
    namespace = "com.rafaelpaula.beamdocs.core.ui"
    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core:common"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.coil.compose)

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    debugImplementation(libs.androidx.ui.test.manifest)
}

// RedesignBDesignSyncTest reads the two design documents from disk; without these inputs a docs-only
// edit would leave the test task UP-TO-DATE and the sync check would never look at it.
tasks.withType<Test>().configureEach {
    inputs.files(rootProject.file("docs/design.md"), rootProject.file("docs/design.html"))
        .withPropertyName("redesignBDesignDocs")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
