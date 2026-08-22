plugins {
    id("beamdocs.android.compose.library")
}

android {
    namespace = "com.rafaelpaula.beamdocs.feature.home"
}

dependencies {
    implementation(project(":core:ui"))
    implementation(project(":domain:documents"))
    implementation(project(":domain:folders"))
}
