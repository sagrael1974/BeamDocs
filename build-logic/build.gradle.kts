plugins {
    `kotlin-dsl`
}

group = "com.rafaelpaula.beamdocs.buildlogic"

dependencies {
    compileOnly(libs.android.gradle.plugin)
    compileOnly(libs.kotlin.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("androidLibrary") {
            id = "beamdocs.android.library"
            implementationClass = "com.rafaelpaula.beamdocs.buildlogic.AndroidLibraryConventionPlugin"
        }
        register("androidComposeLibrary") {
            id = "beamdocs.android.compose.library"
            implementationClass = "com.rafaelpaula.beamdocs.buildlogic.AndroidComposeLibraryConventionPlugin"
        }
        register("androidLint") {
            id = "beamdocs.android.lint"
            implementationClass = "com.rafaelpaula.beamdocs.buildlogic.AndroidLintConventionPlugin"
        }
        register("androidHilt") {
            id = "beamdocs.android.hilt"
            implementationClass = "com.rafaelpaula.beamdocs.buildlogic.AndroidHiltConventionPlugin"
        }
        register("androidRoom") {
            id = "beamdocs.android.room"
            implementationClass = "com.rafaelpaula.beamdocs.buildlogic.AndroidRoomConventionPlugin"
        }
        register("kotlinJvmLibrary") {
            id = "beamdocs.kotlin.jvm.library"
            implementationClass = "com.rafaelpaula.beamdocs.buildlogic.KotlinJvmLibraryConventionPlugin"
        }
        register("releasePrivacy") {
            id = "beamdocs.release.privacy"
            implementationClass = "com.rafaelpaula.beamdocs.buildlogic.ReleasePrivacyConventionPlugin"
        }
        register("repositoryScanningTests") {
            id = "beamdocs.repository.scanning.tests"
            implementationClass = "com.rafaelpaula.beamdocs.buildlogic.RepositoryScanningTestsConventionPlugin"
        }
    }
}
