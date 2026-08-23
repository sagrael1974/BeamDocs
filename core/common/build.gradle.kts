plugins {
    id("beamdocs.kotlin.jvm.library")
}

dependencies {
    implementation(libs.coroutines.core)
    implementation(libs.javax.inject)

    testImplementation(libs.junit)
}
