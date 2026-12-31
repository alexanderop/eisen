plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/** The commit the app is built from, so a bug report can name the exact build. */
val commit: String = providers.exec { commandLine("git", "rev-parse", "--short", "HEAD") }
    .standardOutput.asText.map { it.trim() }.getOrElse("unknown")

/** Set in CI. Without them a release build is signed with the debug key. */
val keystorePath: String? = System.getenv("EISEN_KEYSTORE")

/** A build for Google Play (`-Pplay`) leaves out the original food pictures, which show real packages. */
val originalPacks: Boolean = !providers.gradleProperty("play").isPresent

android {
    namespace = "io.github.alexanderop.eisen"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.alexanderop.eisen"
        minSdk = 36
        targetSdk = 37
        if (providers.gradleProperty("performance").isPresent) applicationIdSuffix = ".performance"
        versionCode = (System.getenv("EISEN_VERSION_CODE") ?: "1").toInt()
        versionName = "1.0.0"
        buildConfigField("String", "COMMIT", "\"$commit\"")
        buildConfigField("boolean", "ORIGINAL_PACKS", "$originalPacks")
        // ML Kit's text recognition brings an 11 MB native library for each processor family; with all four the APK weighs
        // 53 MB instead of 23. Phones that run Android 16 (minSdk 36) are 64-bit ARM, and so is the emulator this is tested
        // on; an x86 Chromebook or emulator would need a build of its own.
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("EISEN_KEYSTORE_PASSWORD")
                keyAlias = "eisen"
                keyPassword = System.getenv("EISEN_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // The screen tests in src/test run the real activity under Robolectric: they need the app's resources and assets.
    testOptions.unitTests.isIncludeAndroidResources = true

    // The tests ship in no APK. Reading them took lint two and a half minutes of a CI run.
    lint.ignoreTestSources = true

    // The exercise pictures and the spoken cues are the PWA's files: one copy for both apps.
    sourceSets["main"].assets.srcDir("../../web/src/assets")
    if (originalPacks) sourceSets["main"].res.srcDir("src/classic/res")
    sourceSets["main"].kotlin.srcDir(if (originalPacks) "src/classic/kotlin" else "src/play/kotlin")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.serialization.json)
    implementation(libs.health.connect)
    // Google's code scanner: the barcode of a product without a camera permission or a camera library of our own.
    implementation(libs.code.scanner)
    // ML Kit's text recognition, bundled: reads a photographed nutrition table on the phone, no download, no network.
    implementation(libs.text.recognition)
    // Gemini Nano through Android's AICore, where the phone has it: names the foods on a photo of a plate, on the phone.
    // The model is the system's, not the app's: nothing of it is in the APK.
    implementation(libs.genai.prompt)
    debugImplementation(libs.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.kotest.property)
    testImplementation(libs.archunit)
    // Screen tests on the JVM: Robolectric is Android without a phone, the Compose test kit taps and reads the screen.
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}

// FixturesTest reads the fixtures of the verify-eisen skill: an edit to one of them runs the tests again.
tasks.withType<Test>().configureEach {
    // The full Robolectric suite retains Android resources across screens and exhausts the default worker heap.
    maxHeapSize = "1536m"
    // The walks take as long as all the screens: side by side in two processes the suite is a fifth faster. Four gain
    // little more and need 6 GB.
    maxParallelForks = 2
    inputs.dir("../../../.claude/skills/verify-eisen/fixtures").withPropertyName("verifyFixtures").withPathSensitivity(PathSensitivity.RELATIVE)
    // SmokeHandlesTest reads the release journey: an edit to eisenctl runs it again.
    inputs.file("../../../.claude/skills/verify-eisen/bin/eisenctl").withPropertyName("verifyDriver").withPathSensitivity(PathSensitivity.RELATIVE)
    // ReleaseJourneyScreenTest takes the steps of the release journey, ReleaseScriptsTest runs these two scripts.
    inputs.file("../../../.claude/skills/verify-eisen/release-journey").withPropertyName("releaseJourney").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.files("../../../bin/release-status", "../../../bin/check-handles").withPropertyName("releaseScripts").withPathSensitivity(PathSensitivity.RELATIVE)
}
