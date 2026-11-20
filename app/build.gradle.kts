import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.baselineprofile)
    id("beamdocs.repository.scanning.tests")
}

val scanPdfOptimizationEnabled = providers.gradleProperty("beamdocs.scanPdfOptimizationEnabled")
    .map(String::toBoolean)
    .orElse(false)

/**
 * Release signing, resolved once at configuration time.
 *
 * Values come from `local.properties` first (gitignored, the developer machine)
 * and from the environment second (CI). There are exactly three outcomes:
 *
 *  1. none of the four values present  -> unsigned build, deliberately. CI has no
 *     keystore; an unsigned bundle still validates R8, the resource shrinker and
 *     `src/release`, which is the whole point of building it there.
 *  2. all four present and the keystore file exists -> signed build.
 *  3. anything in between, or a named keystore that is not on disk -> hard failure.
 *     A partially configured signing setup silently producing an unsigned artifact
 *     is how an unsigned build reaches a store listing.
 *
 * Nothing read is ever echoed. A failure message names the *keys* involved -
 * never a value, and never the resolved keystore path, which carries the
 * account name.
 */
private object SigningKeys {
    const val STORE_FILE = "beamdocs.signing.storeFile"
    const val STORE_PASSWORD = "beamdocs.signing.storePassword"
    const val KEY_ALIAS = "beamdocs.signing.keyAlias"
    const val KEY_PASSWORD = "beamdocs.signing.keyPassword"

    val all = listOf(STORE_FILE, STORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD)

    /** `beamdocs.signing.storeFile` -> `BEAMDOCS_SIGNING_STORE_FILE`. */
    fun envNameOf(key: String): String = key
        .replace(".", "_")
        .replace(Regex("(?<=[a-z0-9])(?=[A-Z])"), "_")
        .uppercase()
}

class ReleaseSigning(
    val storeFile: File,
    val storePassword: String,
    val keyAlias: String,
    val keyPassword: String,
)

val localProperties: Map<String, String> = run {
    val file = rootProject.file("local.properties")
    if (!file.isFile) return@run emptyMap()
    val properties = Properties()
    file.inputStream().use(properties::load)
    properties.stringPropertyNames().associateWith(properties::getProperty)
}

fun signingValueOf(key: String): String? =
    (localProperties[key] ?: System.getenv(SigningKeys.envNameOf(key)))
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

val releaseSigning: ReleaseSigning? = run {
    val values = SigningKeys.all.associateWith(::signingValueOf)
    val missing = values.filterValues { it == null }.keys

    // Mode 1: nothing configured at all.
    if (missing.size == SigningKeys.all.size) return@run null

    // Mode 3a: partial configuration.
    if (missing.isNotEmpty()) {
        throw GradleException(
            "Release signing is only partially configured. Missing: " +
                missing.sorted().joinToString(", ") +
                ". Set every value in local.properties (or as " +
                missing.sorted().joinToString(", ") { SigningKeys.envNameOf(it) } +
                "), or none of them for a deliberately unsigned build."
        )
    }

    val storeFile = rootProject.file(values.getValue(SigningKeys.STORE_FILE)!!)
    // Mode 3b: a keystore was named but is not there. The resolved path is not
    // printed - it carries the account name, and the project bans file paths in
    // logs. The developer supplied the value and can read it back themselves.
    if (!storeFile.isFile) {
        throw GradleException(
            "Release signing names a keystore that is not on disk. Check " +
                "${SigningKeys.STORE_FILE}; a relative value resolves against " +
                "the repository root."
        )
    }

    // Mode 2.
    ReleaseSigning(
        storeFile = storeFile,
        storePassword = values.getValue(SigningKeys.STORE_PASSWORD)!!,
        keyAlias = values.getValue(SigningKeys.KEY_ALIAS)!!,
        keyPassword = values.getValue(SigningKeys.KEY_PASSWORD)!!,
    )
}

android {
    namespace = "com.rafaelpaula.beamdocs"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.rafaelpaula.beamdocs"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "com.rafaelpaula.beamdocs.HiltGraphTestRunner"
        // Hilt graph tests need HiltTestApplication and run on their own (see HiltGraphTestRunner).
        testInstrumentationRunnerArguments["notAnnotation"] = "com.rafaelpaula.beamdocs.HiltGraphTest"
    }

    signingConfigs {
        releaseSigning?.let { signing ->
            create("release") {
                storeFile = signing.storeFile
                storePassword = signing.storePassword
                keyAlias = signing.keyAlias
                keyPassword = signing.keyPassword
            }
        }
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
            // Absent in mode 1 - an unsigned validation bundle, on purpose.
            signingConfig = signingConfigs.findByName("release")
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

    sourceSets {
        // The preserved `.bdbak` archives (D4) are kept once, as `:data:backup` test resources; the
        // device restore test reads the same bytes as instrumentation assets.
        getByName("androidTest").assets.directories.add(rootProject.file("data/backup/src/test/resources/bdbak-preserved").path)
        // The BK4 content fingerprint is compared on a device and tested on the JVM: one source.
        // Kotlin directories: with AGP 9 built-in Kotlin a `java` source dir is not compiled as Kotlin.
        getByName("test").kotlin.directories.add("src/sharedTest/java")
        getByName("androidTest").kotlin.directories.add("src/sharedTest/java")
    }
}

// `StringResourceContractTest` walks every module's `values*/strings.xml` from the
// repository root, so those files are inputs of this task even though Gradle cannot
// infer that from the test source set. Without this, a commit that touches only
// translations leaves the task UP-TO-DATE and the localization gate never runs -
// exactly the class of commit it exists to police.
tasks.withType<Test>().configureEach {
    // `DeviceQaInstallSafetyContractTest` reads one property from the file, so only its value is an
    // input: an unrelated edit to gradle.properties no longer reruns every test of this module.
    inputs.property(
        "deviceQaInstallSafety",
        providers.fileContents(rootProject.layout.projectDirectory.file("gradle.properties")).asText
            .map { text ->
                val properties = Properties()
                properties.load(text.reader())
                properties.getProperty("android.injected.androidTest.leaveApksInstalledAfterRun") ?: "unset"
            }
    )
    inputs.files(
        fileTree(rootDir) {
            include("**/src/main/res/values*/strings.xml")
            exclude("**/build/**")
        }
    )
        .withPropertyName("localizationStringResources")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

kotlin {
    jvmToolchain(17)
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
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
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigationevent.compose)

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
    implementation(libs.hilt.lifecycle.viewmodel.compose)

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
    // Hilt graph tests only (HiltGraphTestRunner); every other instrumented test keeps ScannerApp.
    androidTestImplementation(libs.hilt.android.testing)
    androidTestImplementation(libs.androidx.work.testing)
    kspAndroidTest(libs.hilt.compiler)
    baselineProfile(project(":benchmark"))
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
