plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.parcelize)
}

android {
    namespace = "app.quranhub.prdownloader_service"
    compileSdk {
        version = release(libs.versions.compileSdkVersion.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinorVersion.get().toInt()
        }
    }

    defaultConfig {
        minSdk = libs.versions.minSdkVersion.get().toInt()

        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    lint {
        abortOnError = false
    }
}

dependencies {
    implementation(libs.core.ktx)
    implementation(libs.timber)

    api(libs.prdownloader)
}
