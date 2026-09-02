plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.baselineprofile)
}

val scanPdfOptimizationEnabled = providers.gradleProperty("beamdocs.scanPdfOptimizationEnabled")
    .map(String::toBoolean)
    .orElse(false)

android {
    namespace = "com.rafaelpaula.beamdocs"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.rafaelpaula.beamdocs"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            buildConfigField(
                "boolean",
                "SCAN_PDF_OPTIMIZATION_ENABLED",
                scanPdfOptimizationEnabled.get().toString()
            )
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            buildConfigField("boolean", "SCAN_PDF_OPTIMIZATION_ENABLED", "false")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.all {
            it.systemProperty(
                "beamdocs.exportDocumentTypeModel",
                System.getProperty("beamdocs.exportDocumentTypeModel") ?: "false"
            )
        }
    }

    androidResources {
        noCompress += "tflite"
    }
}

// `StringResourceContractTest` walks every module's `values*/strings.xml` from the
// repository root, so those files are inputs of this task even though Gradle cannot
// infer that from the test source set. Without this, a commit that touches only
// translations leaves the task UP-TO-DATE and the localization gate never runs -
// exactly the class of commit it exists to police.
tasks.withType<Test>().configureEach {
    inputs.files(
        fileTree(rootDir) {
            include("**/src/main/res/values*/strings.xml")
            exclude("**/build/**")
        }
    )
        .withPropertyName("localizationStringResources")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:navigation-contract"))
    implementation(project(":core:notifications"))
    implementation(project(":core:platform"))
    implementation(project(":core:privacy"))
    implementation(project(":core:scanner"))
    implementation(project(":core:security"))
    implementation(project(":core:settings"))
    implementation(project(":core:storage"))
    implementation(project(":core:ui"))
    implementation(project(":data:backup"))
    implementation(project(":data:documents"))
    implementation(project(":data:ocr"))
    implementation(project(":data:settings"))
    implementation(project(":data:signatures"))
    implementation(project(":domain:backup"))
    implementation(project(":domain:documents"))
    implementation(project(":domain:folders"))
    implementation(project(":domain:ocr"))
    implementation(project(":domain:signatures"))
    implementation(project(":feature:document"))
    implementation(project(":feature:backup"))
    implementation(project(":feature:folders"))
    implementation(project(":feature:home"))
    implementation(project(":feature:postscan"))
    implementation(project(":feature:scan"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:signatures"))
    implementation(project(":ui:document-contract"))
    implementation(project(":ui:signing-contract"))

    // AndroidX Core
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    // Compose BOM
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    // Coroutines
    implementation(libs.coroutines.android)
    implementation(libs.coroutines.play.services)

    // JSON
    implementation(libs.kotlinx.serialization.json)

    // Room composition root
    implementation(libs.room.runtime)

    // ML Kit Document Scanner
    implementation(libs.mlkit.document.scanner)
    implementation(libs.mlkit.text.recognition)
    debugImplementation(libs.litert)

    // Coil
    implementation(libs.coil.compose)

    // Timber
    implementation(libs.timber)

    // DataStore
    implementation(libs.datastore.preferences)

    // WorkManager
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.hilt.work)
    ksp(libs.hilt.compiler.androidx)
    implementation(libs.androidx.profileinstaller)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.coroutines.test)
    // Architecture size gates parse Kotlin sources with PSI instead of regex.
    testImplementation(libs.kotlin.compiler.embeddable)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.room.testing)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    baselineProfile(project(":benchmark"))
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
