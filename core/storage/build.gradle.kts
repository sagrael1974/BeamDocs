plugins {
    id("beamdocs.android.library")
}

android {
    namespace = "com.rafaelpaula.beamdocs.core.storage"
}

dependencies {
    api(project(":core:common"))
    api(project(":core:privacy"))
    implementation(project(":core:security"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.hilt.android)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.coroutines.test)
}
