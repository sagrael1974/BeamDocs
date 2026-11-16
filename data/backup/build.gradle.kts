plugins {
    id("beamdocs.android.library")
    id("beamdocs.android.hilt")
}

android {
    namespace = "com.rafaelpaula.beamdocs.data.backup"

    defaultConfig {
        buildConfigField("String", "VERSION_NAME", "\"1.0.0\"")
    }

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:platform"))
    implementation(project(":core:privacy"))
    implementation(project(":core:settings"))
    implementation(project(":core:storage"))
    implementation(project(":data:documents"))
    implementation(project(":domain:backup"))
    implementation(project(":domain:documents"))
    implementation(project(":domain:folders"))
    implementation(project(":domain:ocr"))
    implementation(project(":domain:signatures"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.hilt.work)
    ksp(libs.hilt.compiler.androidx)
    implementation(libs.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.timber)
}
