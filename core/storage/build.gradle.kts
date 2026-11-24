plugins {
    id("beamdocs.android.library")
    id("beamdocs.android.hilt")
}

android {
    namespace = "com.rafaelpaula.beamdocs.core.storage"
}

dependencies {
    api(project(":core:artifact"))
    api(project(":core:common"))
    api(project(":core:privacy"))
    implementation(project(":core:scanner"))
    implementation(project(":core:security"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.hilt.android)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.coroutines.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}
