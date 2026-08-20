plugins {
    id("beamdocs.kotlin.jvm.library")
}

dependencies {
    api(project(":core:artifact"))

    implementation(libs.kotlinx.serialization.json)
}
