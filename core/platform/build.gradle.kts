plugins {
    id("beamdocs.android.library")
}

android {
    namespace = "com.rafaelpaula.beamdocs.core.platform"
}

dependencies {
    api(libs.androidx.core.ktx)

    testImplementation(libs.junit)
}
