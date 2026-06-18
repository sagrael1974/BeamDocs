plugins {
    id("beamdocs.android.library")
    id("beamdocs.android.room")
}

android {
    namespace = "com.rafaelpaula.beamdocs.data.documents"
}

dependencies {
    api(project(":domain:documents"))
    api(project(":domain:folders"))
    api(project(":domain:backup"))

    implementation(project(":core:privacy"))
    implementation(project(":core:common"))
    implementation(project(":core:storage"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.coroutines.android)
    implementation(libs.javax.inject)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.coroutines.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.room.testing)
}
