plugins {
    id("beamdocs.android.compose.library")
    id("beamdocs.android.hilt")
}

android {
    namespace = "com.rafaelpaula.beamdocs.feature.signatures"
}

dependencies {
    implementation(project(":core:platform"))
    implementation(project(":core:privacy"))
    implementation(project(":core:scanner"))
    implementation(project(":core:storage"))
    implementation(project(":core:ui"))
    implementation(project(":data:signatures"))
    implementation(project(":domain:documents"))
    implementation(project(":domain:signatures"))
    implementation(project(":ui:document-contract"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.coil.compose)
    implementation(libs.coroutines.android)
    implementation(libs.hilt.navigation.compose)
}
