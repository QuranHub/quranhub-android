plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
    alias(libs.plugins.crashlytics)
    alias(libs.plugins.firebase.perf)
    alias(libs.plugins.room)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.paparazzi)
}

android {
    namespace = "app.quranhub"
    compileSdk {
        version = release(libs.versions.compileSdkVersion.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinorVersion.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "app.quranhub"
        minSdk = libs.versions.minSdkVersion.get().toInt()
        targetSdk = libs.versions.targetSdkVersion.get().toInt()
        versionCode = 22
        versionName = "2.0.0"

        testInstrumentationRunner = "app.quranhub.QuranhubTestRunner"
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )

            buildConfigField("boolean", "ANALYTICS_ALLOWED", "true")
            manifestPlaceholders["enableCrashlytics"] = true
            manifestPlaceholders["enablePerfLogcat"] = false
            manifestPlaceholders["appLabel"] = "@string/quranhub"
            manifestPlaceholders["launcherLabel"] = "@string/app_name"
        }
        debug {
            isMinifyEnabled = false
            // Lets tests wipe app data without touching an installed release build.
            applicationIdSuffix = ".debug"

            // -Panalytics turns it on to check events in DebugView.
            buildConfigField("boolean", "ANALYTICS_ALLOWED", "${providers.gradleProperty("analytics").isPresent}")
            manifestPlaceholders["enableCrashlytics"] = false
            manifestPlaceholders["enablePerfLogcat"] = true
            manifestPlaceholders["appLabel"] = "Quran Debug"
            manifestPlaceholders["launcherLabel"] = "Quran Debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    bundle {
        language {
            enableSplit = false
        }
    }
    lint {
        // False positive: play-services asks for Fragment 1.1.0, but 1.5.4 is what resolves, and the app has no Fragments.
        disable += "InvalidFragmentVersionForActivityResult"
    }

    testOptions {
        execution = "ANDROIDX_TEST_ORCHESTRATOR"
        animationsDisabled = true
        unitTests {
            // Framework stubs missing from layoutlib return defaults instead of throwing on the JVM
            isReturnDefaultValues = true
            // UserDatabaseMigrationTest reads these files directly, so Gradle can't see them as inputs
            all { it.inputs.dir("schemas").withPathSensitivity(PathSensitivity.RELATIVE) }
        }
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // Misc.
    implementation(libs.core)
    implementation(libs.core.splashscreen)
    implementation(libs.timber)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.androidx.annotation)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)

    // UI-related
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    // Compose
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.viewmodel.navigation3)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)

    // Downloads
    implementation(libs.work.runtime)
    implementation(libs.okhttp)

    // Room
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)

    // Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.appcheck.playintegrity)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.perf)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.mockk)
    testImplementation(libs.room.testing)
    testImplementation(libs.sqlite.bundled.jvm)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.coil.test)
    androidTestUtil(libs.androidx.test.orchestrator)
}
