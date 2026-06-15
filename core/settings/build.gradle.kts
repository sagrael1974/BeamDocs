plugins {
    id("beamdocs.android.library")
}

android {
    namespace = "com.rafaelpaula.beamdocs.core.settings"
}

dependencies {
    implementation(project(":core:privacy"))

    implementation(libs.coroutines.core)
}
