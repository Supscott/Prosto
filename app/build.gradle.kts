import java.time.Duration
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("ee.schimke.composeai.preview") version "2.12.0"
}

composePreview {
    variant.set("debug")
    sdkVersion.set(35)
    enabled.set(true)
}

val localProperties =
    Properties().apply { rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }

// Public by design: the address of the builder's server and the key that only lets the app reach its sign-in.
val builderServerUrl: String = localProperties.getProperty("builder.serverUrl", "").trim()
val builderServerKey: String = localProperties.getProperty("builder.serverKey", "").trim()

// The number of the Google Cloud project linked to the app in Play Console; also public.
val cloudProjectNumber: Long = localProperties.getProperty("play.cloudProjectNumber", "").trim().toLongOrNull() ?: 0L

// The developer's OpenRouter key for the AI script builder (stage 1). It goes into debug builds only:
// a build with a key must not be published, so every other build always gets an empty one.
val openRouterKey: String = localProperties.getProperty("openrouter.apiKey", "").trim()

android {
    namespace = "com.jestk.browser"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.jestk.browser"
        minSdk = 26
        targetSdk = 36
        versionCode = 26
        versionName = "0.21.0"

        buildConfigField("String", "OPENROUTER_API_KEY", "\"\"")
        buildConfigField("String", "BUILDER_SERVER_URL", "\"\"")
        buildConfigField("String", "BUILDER_SERVER_KEY", "\"\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
        // The ABIs tools/build_native.sh builds the blocking library for. Without the filter, AndroidX
        // libraries add x86, where the app would run without the native engine.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    // Google's encrypted dependency list in the signing block: F-Droid refuses APKs that carry it.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        debug {
            isDebuggable = true
            applicationIdSuffix = ".debug"
            buildConfigField("String", "OPENROUTER_API_KEY", "\"$openRouterKey\"")
            buildConfigField("String", "BUILDER_SERVER_URL", "\"$builderServerUrl\"")
            buildConfigField("String", "BUILDER_SERVER_KEY", "\"$builderServerKey\"")
        }
        // Release code (R8, resource shrinking) signed with the debug key, installable next to
        // the real app. Use it for startup and page-load measurements (`tools/coldstart_bench.sh`).
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".bench"
            matchingFallbacks += listOf("release")
            isDebuggable = false
        }
        // The bundle for Google Play: release code plus Google's proprietary Play Integrity library, with
        // which the builder's server knows the app. F-Droid and GitHub get `release`, which has neither.
        create("play") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            buildConfigField("String", "BUILDER_SERVER_URL", "\"$builderServerUrl\"")
            buildConfigField("String", "BUILDER_SERVER_KEY", "\"$builderServerKey\"")
            buildConfigField("Long", "CLOUD_PROJECT_NUMBER", "${cloudProjectNumber}L")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/LICENSE.md"
            excludes += "/META-INF/LICENSE-notice.md"
        }
    }

    // Exported Room schemas as assets: MigrationTestHelper reads <FQN>/<version>.json from them. A "test"
    // source set is not enough: Robolectric unit tests read the merged assets of the debug variant
    // (android_merged_assets in test_config.properties), so the schemas (188 KB) ship in debug builds only.
    sourceSets {
        getByName("debug").assets.srcDir("$projectDir/schemas")
        // `appProof` without Google's library; src/play has the one with it.
        listOf("debug", "release", "benchmark").forEach { getByName(it).java.srcDir("src/noplay/java") }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
            all {
                it.maxHeapSize = "2048m"
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        freeCompilerArgs.addAll(
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
        )
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// A hung test JVM once held the Gradle lock for 23 minutes (PRO-97): fail the task after 15 minutes
// (the backstop for the whole task). One hung test is cut much earlier by gradle/test-watchdog.gradle.kts (PRO-164).
tasks.withType<Test>().configureEach {
    timeout.set(Duration.ofMinutes(15))
}
apply(from = rootProject.file("gradle/test-watchdog.gradle.kts"))

dependencies {
    // Network & HTTP Client
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // Proprietary, so in the Google Play build only.
    "playImplementation"("com.google.android.play:integrity:1.7.0")
    // The library brings an old Fragment, with which registerForActivityResult loses results.
    constraints { "playImplementation"("androidx.fragment:fragment:1.8.5") }

    // AndroidX Core & Lifecycle
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.media:media:1.7.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    // Kotlin Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")

    // Jetpack Compose BOM & UI
    val composeBom = platform("androidx.compose:compose-bom:2025.12.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    // Tonal palettes for a workspace colour; Material You covers only the wallpaper.
    implementation("com.materialkolor:material-kolor:2.0.0")
    implementation("androidx.compose.material:material-icons-extended")

    // Android WebKit & System WebView
    implementation("androidx.webkit:webkit:1.18.0")
    implementation("androidx.browser:browser:1.9.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")

    // Room Database
    val roomVersion = "2.6.1"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // Image Loading (Favicons, Snapshot Thumbnails)
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-svg:2.7.0")

    // Debug Tooling
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    // Unit Testing (JVM)
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("androidx.work:work-testing:2.9.1")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation("androidx.room:room-testing:$roomVersion")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit-ktx:1.2.1")
    testImplementation("androidx.arch.core:core-testing:2.2.0")
    testImplementation("com.google.truth:truth:1.4.4")

    // Robolectric (JVM) composable testing
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")

    // Instrumented Testing
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
}
