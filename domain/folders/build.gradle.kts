plugins {
    id("beamdocs.kotlin.jvm.library")
}

dependencies {
    api(project(":domain:documents"))

    implementation(libs.coroutines.core)
    implementation(libs.javax.inject)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.mockito.kotlin)
}
