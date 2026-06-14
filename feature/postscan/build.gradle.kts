plugins {
    id("beamdocs.android.compose.library")
}

android {
    namespace = "com.rafaelpaula.beamdocs.feature.postscan"
}

dependencies {
    implementation(project(":core:storage"))
    implementation(project(":core:ui"))
    implementation(project(":domain:documents"))
    implementation(project(":domain:folders"))
    implementation(project(":ui:document-contract"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.coil.compose)

    testImplementation(libs.junit)
}
