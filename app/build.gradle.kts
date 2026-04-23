import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    // Apply google-services plugin at the BOTTOM of plugins (Firebase requirement)
    alias(libs.plugins.google.services)
}

// Read local.properties — this file is in .gitignore so it's never pushed to GitHub
val localProperties = Properties()
val localPropertiesFile = rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    localProperties.load(localPropertiesFile.inputStream())
}

android {
    namespace = "com.example.smartscannotes"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.smartscannotes"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Inject the token from local.properties into BuildConfig
        // BuildConfig.HUGGINGFACE_TOKEN becomes available in Java code after build
        buildConfigField(
            "String",
            "HUGGINGFACE_TOKEN",
            "\"${localProperties.getProperty("huggingface.api.token", "")}\""
        )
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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    // Required to generate the BuildConfig class
    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    implementation(libs.recyclerview)

    // Firebase Authentication — handles login, register, logout
    implementation(libs.firebase.auth)

    // CameraX — modern camera library (preview + image capture)
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)      // actual camera hardware driver
    implementation(libs.camera.lifecycle)    // ties camera start/stop to Activity lifecycle
    implementation(libs.camera.view)         // provides PreviewView widget

    // ML Kit Text Recognition — reads text from images (OCR)
    implementation(libs.mlkit.text.recognition)

    // OkHttp — makes HTTP requests to the HuggingFace API
    implementation(libs.okhttp)

    // Gson — parses the JSON response from HuggingFace into Java objects
    implementation(libs.gson)

    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}
