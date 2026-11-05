plugins {
    id("beamdocs.android.library")
    id("beamdocs.repository.scanning.tests")
}

android {
    namespace = "com.rafaelpaula.beamdocs.core.privacy"
}

dependencies {
    implementation(libs.hilt.android)
    implementation(libs.timber)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.kotlin)
}
