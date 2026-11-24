plugins {
    id("beamdocs.android.library")
    id("beamdocs.android.hilt")
}

android {
    namespace = "com.rafaelpaula.beamdocs.core.scanner"

    // Tests in other modules build a scanner result only through these fixtures: the constructor
    // of the ML Kit origin type is internal to :core:scanner main (SEC2i-b).
    testFixtures {
        enable = true
    }
}

dependencies {
    implementation(project(":core:privacy"))
    implementation(project(":core:storage"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.coroutines.core)
    implementation(libs.hilt.android)
    implementation(libs.mlkit.document.scanner)

    testFixturesImplementation(project(":core:privacy"))

    testImplementation(project(":core:security"))
    testImplementation(libs.junit)
    testImplementation(libs.mockito.kotlin)
}
