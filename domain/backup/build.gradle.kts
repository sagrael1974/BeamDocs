plugins {
    id("beamdocs.kotlin.jvm.library")
}

dependencies {
    api(project(":domain:documents"))
    api(project(":domain:folders"))

    implementation(libs.coroutines.core)
    implementation(libs.javax.inject)
}
