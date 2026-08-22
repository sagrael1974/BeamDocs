plugins {
    id("beamdocs.android.library")
}

android {
    namespace = "com.rafaelpaula.beamdocs.testutils.android"
}

dependencies {
    implementation(project(":test-utils:common"))
}
