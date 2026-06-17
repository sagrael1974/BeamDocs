plugins {
    id("beamdocs.android.library")
}

android {
    namespace = "com.rafaelpaula.beamdocs.core.settings"
}

dependencies {
    api(project(":domain:documents"))

    implementation(project(":core:privacy"))

    implementation(libs.coroutines.core)
}
