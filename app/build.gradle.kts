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
    compileSdk = libs.versions.compileSdkVersion.get().toInt()

    defaultConfig {
        applicationId = "app.quranhub"
        minSdk = libs.versions.minSdkVersion.get().toInt()
        targetSdk = libs.versions.targetSdkVersion.get().toInt()
        versionCode = 21
        versionName = "1.10.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )

            manifestPlaceholders["enableCrashlytics"] = true
            manifestPlaceholders["enablePerfLogcat"] = false
        }
        debug {
            isMinifyEnabled = false

            manifestPlaceholders["enableCrashlytics"] = false
            manifestPlaceholders["enablePerfLogcat"] = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        viewBinding = true
        dataBinding = true
        buildConfig = true
        compose = true
    }

    bundle {
        language {
            enableSplit = false
        }
    }
    lint {
        abortOnError = false
    }

    sourceSets {
        // Exported Room schemas, read by MigrationTestHelper in the JVM (Robolectric) tests.
        // Robolectric only sees the main variant's merged assets, so they go in the debug
        // source set (a few KB of JSON, debug builds only; release is unaffected).
        getByName("debug").assets.directories.add("$projectDir/schemas")
    }

    testOptions {
        unitTests {
            // android.util.Log etc. return defaults instead of throwing on the JVM
            isReturnDefaultValues = true
            // Robolectric (Room DAO/migration tests) needs the merged resources and assets
            isIncludeAndroidResources = true
        }
    }
}

// Paparazzi's layoutlib replaces the stub android.jar (and clashes with Robolectric) in the test
// JVM, so snapshot tests run alone with -Ppaparazzi and layoutlib is left out otherwise.
val snapshotTests = project.hasProperty("paparazzi")
tasks.withType<Test>().configureEach {
    useJUnit {
        if (snapshotTests) {
            includeCategories("app.quranhub.testutil.SnapshotTest")
        } else {
            excludeCategories("app.quranhub.testutil.SnapshotTest")
        }
    }
}
if (!snapshotTests) {
    configurations.matching { it.name.endsWith("UnitTestRuntimeClasspath") }.configureEach {
        exclude(group = "com.android.tools.layoutlib", module = "layoutlib")
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // Misc.
    implementation(libs.core.ktx)
    implementation(libs.appcompat)
    implementation(libs.activity.ktx)
    implementation(libs.fragment.ktx)
    implementation(libs.easypermissions)
    implementation(libs.androidx.annotation)
    implementation(libs.kotlin.parcelize.runtime)
    implementation(libs.kotlinx.coroutines.android)

    // UI-related
    implementation(libs.glide)
    ksp(libs.glide.ksp)
    implementation(libs.material)
    implementation(libs.constraintlayout)
    implementation(libs.materialdrawer)
    implementation(libs.cardview)
    implementation(libs.recyclerview)
    implementation(libs.legacy.support.v4)
    implementation(libs.expandabletextview)
    implementation(libs.expandablerecyclerview)
    implementation(libs.recyclerview.fastscroll)
    implementation(libs.spectrum)
    implementation(libs.viewpager)
    implementation(libs.sdp.android)
    implementation(libs.ssp.android)
    implementation(libs.fancyshowcaseview)
    implementation(libs.circular.progress.button)

    // Compose
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)

    // Downloads
    implementation(project(":lib:prdownloader-service"))

    // Room
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // Lifecycle, ViewModel & LiveData
    implementation(libs.lifecycle.viewmodel.ktx)
    implementation(libs.lifecycle.livedata.ktx)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.common.java8)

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
    testImplementation(libs.robolectric)
    testImplementation(libs.room.testing)
    testImplementation(libs.sqlite.bundled.jvm)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.espresso.core)
}
