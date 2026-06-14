plugins {
    id("beamdocs.android.library")
}

android {
    namespace = "com.rafaelpaula.beamdocs.core.scanner"
}

dependencies {
    implementation(project(":core:privacy"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.hilt.android)
    implementation(libs.mlkit.document.scanner)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.kotlin)
}
