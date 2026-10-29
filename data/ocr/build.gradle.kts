plugins {
    id("beamdocs.android.library")
    id("beamdocs.android.hilt")
}

android {
    namespace = "com.rafaelpaula.beamdocs.data.ocr"

    defaultConfig {
        // Recorded in the image smoke manifest (OcrImageQualitySmokeInstrumentedTest).
        testInstrumentationRunnerArguments["mlkitTextRecognition"] = libs.versions.mlkitTextRecognition.get()
        testInstrumentationRunnerArguments["mlkitLanguageId"] = libs.versions.mlkitLanguageId.get()
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:privacy"))
    implementation(project(":core:settings"))
    implementation(project(":core:storage"))
    implementation(project(":data:documents"))
    implementation(project(":domain:documents"))
    implementation(project(":domain:ocr"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.hilt.work)
    ksp(libs.hilt.compiler.androidx)
    implementation(libs.coroutines.android)
    implementation(libs.coroutines.play.services)
    implementation(libs.mlkit.language.id)
    implementation(libs.mlkit.text.recognition)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.coroutines.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(project(":domain:folders"))
    androidTestImplementation(project(":test-utils:common"))
    androidTestImplementation(libs.androidx.test.runner)
}
