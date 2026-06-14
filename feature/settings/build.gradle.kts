plugins {
    id("beamdocs.android.compose.library")
    id("beamdocs.android.hilt")
}

android {
    namespace = "com.rafaelpaula.beamdocs.feature.settings"
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:navigation-contract"))
    implementation(project(":core:platform"))
    implementation(project(":core:privacy"))
    implementation(project(":core:scanner"))
    implementation(project(":core:ui"))
    implementation(project(":data:backup"))
    implementation(project(":data:settings"))
    implementation(project(":data:signatures"))
    implementation(project(":domain:backup"))
    implementation(project(":domain:signatures"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.coil.compose)
    implementation(libs.coroutines.android)
    implementation(libs.hilt.navigation.compose)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.coroutines.test)
}
