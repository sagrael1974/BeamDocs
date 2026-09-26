plugins {
    id("beamdocs.kotlin.jvm.library")
}

dependencies {
    api(project(":domain:documents"))

    implementation(project(":core:common"))
    implementation(libs.coroutines.core)
    implementation(libs.javax.inject)

    testImplementation(project(":test-utils:common"))
    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.mockito.kotlin)
}
