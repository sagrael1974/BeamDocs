plugins {
    id("beamdocs.android.library")
}

android {
    namespace = "com.rafaelpaula.beamdocs.core.notifications"
}

dependencies {
    implementation(libs.androidx.core.ktx)

    testImplementation(libs.junit)
}
