import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

// Signing details are never committed. Copy keystore.properties.example to
// app/keystore.properties (or pass ARSD_KEYSTORE_* env vars) for release signing.
val keystoreProps = Properties().apply {
    val f = listOf(file("keystore.properties"), file("/downloads/android-build/keystore.properties"))
        .firstOrNull { it.exists() }
    f?.inputStream()?.use { load(it) }
}

// The app shows what each version changed, so the change list has to be inside the app.
val copyChangelog by tasks.registering(Copy::class) {
    from(rootProject.file("docs/CHANGELOG.md"))
    into(layout.projectDirectory.dir("src/main/assets"))
    rename { "changelog.md" }
}

tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(copyChangelog) }

android {
    namespace = "com.arsdportal"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.arsdportal"
        minSdk = 23
        targetSdk = 35
        versionCode = 194
        versionName = "4.1.3"
        multiDexEnabled = true
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            val storePath = keystoreProps.getProperty("storefile") ?: System.getenv("ARSD_KEYSTORE_PATH")
            val storePass = keystoreProps.getProperty("storepass") ?: System.getenv("ARSD_KEYSTORE_PASS")
            val alias = keystoreProps.getProperty("keyalias") ?: System.getenv("ARSD_KEY_ALIAS")
            val keyPass = keystoreProps.getProperty("keypass") ?: System.getenv("ARSD_KEY_PASS") ?: storePass
            if (!storePath.isNullOrBlank() && !storePass.isNullOrBlank() && !alias.isNullOrBlank()) {
                storeFile = file(storePath)
                storePassword = storePass
                keyAlias = alias
                keyPassword = keyPass
            }
        }
    }

    buildTypes {
        debug {
            // So his own build sits next to the app he uses daily instead of replacing it.
            // The release application id is unchanged; only the debug variant is renamed.
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val relSigning = signingConfigs.getByName("release")
            if (relSigning.storeFile != null) {
                signingConfig = relSigning
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    lint {
        checkReleaseBuilds = true
        // Lint is a gate now: a release cannot ship past a real lint error. CI runs the same
        // check on every push, so a lint failure is caught before a release, not during one.
        abortOnError = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    testOptions {
        unitTests {
            // Robolectric needs the app's resources to draw a screen.
            isIncludeAndroidResources = true
            all { test ->
                // Write the PNGs rather than comparing them, so CI always has pictures to publish.
                test.systemProperty("roborazzi.test.record", "true")
                // The design renders run only when a render pass asks for them, so an ordinary
                // test run and a release build skip them instead of failing on them.
                test.systemProperty("arsd.render.screens", System.getenv("ARSD_RENDER_SCREENS") ?: "0")
                // A render needs Robolectric's runtime jars from the network, and a design picture
                // must never be the reason a test run or a release goes red. The renders therefore
                // run only in their own task, never in the ordinary unit test task.
                if (name != "renderScreens") {
                    test.filter { excludeTestsMatching("com.arsdportal.screenshots.*") }
                }
                // The theme crash walk draws a family's worth of screens per test and needs a
                // process to itself; it runs as its own task, from `check`.
                if (name != "themeSafety") {
                    test.filter { excludeTestsMatching("com.arsdportal.ui.theme.ThemeWalk*") }
                }
            }
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

// The design renders, for looking at screens while building them. Not part of CI, not part of
// a release: run it with ARSD_RENDER_SCREENS=1 and read the PNGs it writes.
tasks.register<Test>("renderScreens") {
    group = "verification"
    description = "Renders the app's screens to PNGs for design review."
    val debugUnitTest = tasks.named<Test>("testDebugUnitTest")
    testClassesDirs = debugUnitTest.get().testClassesDirs
    classpath = debugUnitTest.get().classpath
    systemProperty("roborazzi.test.record", "true")
    systemProperty("arsd.render.screens", "1")
    filter { includeTestsMatching("com.arsdportal.screenshots.*") }
    outputs.upToDateWhen { false }
}

// The theme crash walk: every main screen, inside every theme, drawn. One JVM per test, because
// each test draws a family's worth of screens and a small machine cannot hold them all at once.
// The pictures are small on purpose; the big ones are the design renders.
tasks.register<Test>("themeSafety") {
    group = "verification"
    description = "Draws every main screen inside every theme, one JVM per theme."
    val debugUnitTest = tasks.named<Test>("testDebugUnitTest")
    testClassesDirs = debugUnitTest.get().testClassesDirs
    classpath = debugUnitTest.get().classpath
    systemProperty("robolectric.graphicsMode", "NATIVE")
    filter { includeTestsMatching("com.arsdportal.ui.theme.ThemeWalk*") }
    forkEvery = 1
    maxHeapSize = "448m"
    // The walk prints a line per theme saying what it drew, so a run can be read rather than
    // guessed at.
    testLogging { showStandardStreams = true }
    outputs.upToDateWhen { false }
}

// A theme that breaks a screen is a failed build, not a bug report.
tasks.named("check") { dependsOn("themeSafety") }

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    // The phone's own splash screen, so the first frame is drawn by the system instead of a blank
    // window. Nothing here waits: the splash leaves as soon as the app can draw.
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.2")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.compose.material:material-icons-extended")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("org.jsoup:jsoup:1.17.2")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    implementation("com.google.zxing:core:3.5.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    // Pushes only carry what the pipeline already parsed; nothing is measured or reported back.
    implementation("com.google.firebase:firebase-messaging:24.0.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation("org.json:json:20231013")
    // Screenshots on the JVM: Robolectric draws the Compose tree, Roborazzi writes the PNG.
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.26.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.26.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    androidTestImplementation(platform("androidx.compose:compose-bom:2024.06.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
