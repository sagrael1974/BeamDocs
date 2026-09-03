plugins {
    id("beamdocs.android.library")
    id("beamdocs.android.hilt")
}

android {
    namespace = "com.rafaelpaula.beamdocs.data.settings"
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:privacy"))
    implementation(project(":core:settings"))
    implementation(project(":domain:documents"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.coroutines.android)
    implementation(libs.datastore.preferences)

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
