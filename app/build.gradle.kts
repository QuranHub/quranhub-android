plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.ksp)
    alias(libs.plugins.google.services)
    alias(libs.plugins.crashlytics)
    alias(libs.plugins.firebase.perf)
    alias(libs.plugins.room)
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

    // Security pin (GHSA-xxph-c9ww-hj94, CVE-2023-2976, CVE-2020-8908): Firebase brings in Guava transitively
    // (33.6.0-android via Firestore/gRPC at runtime, 31.1-android via Analytics at compile time), and the latest
    // firebase-bom still doesn't ship a patched one. Remove once Firebase's own Guava is >= 33.7.2.
    constraints {
        implementation(libs.guava) {
            because("Firebase's transitive Guava is below 33.7.2, which has known vulnerabilities")
        }
    }

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.mockk)
    testImplementation(libs.robolectric)
    testImplementation(libs.room.testing)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.espresso.core)
}
