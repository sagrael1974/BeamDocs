plugins {
    id("beamdocs.android.compose.library")
    id("beamdocs.android.hilt")
}

android {
    namespace = "com.rafaelpaula.beamdocs.feature.document"
    sourceSets {
        // The list ViewModel's in-memory wiring and fakes, shared by the JVM tests and the device
        // tests that host the real ViewModel (Start return, App Flow "Return to Start").
        // Kotlin directories: with AGP 9 built-in Kotlin a `java` source dir is not compiled as Kotlin.
        getByName("test").kotlin.directories.add("src/sharedTest/java")
        getByName("androidTest").kotlin.directories.add("src/sharedTest/java")
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:navigation-contract"))
    implementation(project(":core:platform"))
    implementation(project(":core:privacy"))
    implementation(project(":core:storage"))
    implementation(project(":core:ui"))
    implementation(project(":domain:backup"))
    implementation(project(":domain:documents"))
    implementation(project(":domain:folders"))
    implementation(project(":domain:ocr"))
    implementation(project(":ui:document-contract"))
    implementation(project(":ui:pdf-viewer"))
    implementation(project(":ui:signing-contract"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.coil.compose)
    implementation(libs.coroutines.android)
    implementation(libs.hilt.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.timber)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.coroutines.test)
    debugImplementation(libs.androidx.ui.test.manifest)
}
