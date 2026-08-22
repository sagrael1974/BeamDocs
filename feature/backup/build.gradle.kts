plugins {
    id("beamdocs.android.compose.library")
}

android {
    namespace = "com.rafaelpaula.beamdocs.feature.backup"
}

dependencies {
    implementation(project(":core:ui"))
    implementation(project(":domain:backup"))
}
