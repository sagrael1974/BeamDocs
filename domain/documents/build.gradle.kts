plugins {
    id("beamdocs.kotlin.jvm.library")
}

dependencies {
    api(project(":domain:ocr"))

    implementation(libs.coroutines.core)
    implementation(libs.javax.inject)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(project(":test-utils:common"))
    testImplementation(libs.coroutines.test)
}
