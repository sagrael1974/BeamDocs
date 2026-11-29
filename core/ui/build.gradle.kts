plugins {
    id("beamdocs.android.compose.library")
    id("beamdocs.repository.scanning.tests")
}

android {
    namespace = "com.rafaelpaula.beamdocs.core.ui"
    buildFeatures {
        buildConfig = true
    }
}

android {
    sourceSets {
        // Token-sheet inputs shared by the JVM sync test and the emulator render (F4b).
        // Kotlin directories: with AGP 9 built-in Kotlin a `java` source dir is not compiled as Kotlin.
        getByName("test").kotlin.directories.add("src/sharedTest/java")
        getByName("androidTest").kotlin.directories.add("src/sharedTest/java")
    }
}

dependencies {
    implementation(project(":core:common"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.coil.compose)

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    debugImplementation(libs.androidx.ui.test.manifest)
}

// RedesignBDesignSyncTest reads the two design documents from disk; without these inputs a docs-only
// edit would leave the test task UP-TO-DATE and the sync check would never look at it.
tasks.withType<Test>().configureEach {
    inputs.files(rootProject.file("docs/design.md"), rootProject.file("docs/design.html"))
        .withPropertyName("redesignBDesignDocs")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
