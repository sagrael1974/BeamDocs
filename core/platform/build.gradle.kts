plugins {
    id("beamdocs.android.library")
}

android {
    namespace = "com.rafaelpaula.beamdocs.core.platform"
}

dependencies {
    api(project(":core:privacy"))
    api(project(":domain:backup"))
    api(project(":domain:signatures"))

    api(libs.androidx.core.ktx)
    implementation(libs.coroutines.core)

    testImplementation(libs.junit)
}
