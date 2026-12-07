import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val mealDbApiKey = localProperties.getProperty("MEALDB_API_KEY") ?: "1"

android {
    namespace = "com.mealfit"
    compileSdk = 36

    // Release signing is configured from local.properties (gitignored):
    // MEALFIT_RELEASE_KEYSTORE / _KEYALIAS / _STOREPASS / _KEYPASS.
    // Without a keystore a release build falls back to the debug key so it
    // still installs on a test device.
    signingConfigs {
        val keystorePath = localProperties.getProperty("MEALFIT_RELEASE_KEYSTORE")
        if (keystorePath != null && file(keystorePath).isFile) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = localProperties.getProperty("MEALFIT_RELEASE_STOREPASS")
                keyAlias = localProperties.getProperty("MEALFIT_RELEASE_KEYALIAS")
                keyPassword = localProperties.getProperty("MEALFIT_RELEASE_KEYPASS")
            }
        }
    }

    defaultConfig {
        applicationId = "com.mealfit"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            // POCO (arm64) plus the x86_64 emulator; skip 32-bit to keep the APK smaller.
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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

    defaultConfig {
        buildConfigField("String", "MEALDB_API_KEY", "\"$mealDbApiKey\"")
        buildConfigField("String", "MEALDB_BASE_URL", "\"https://www.themealdb.com/api/json/v1/1/\"")
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        // tasks-text ships a JNI library for MediaPipe's on-device LLM
        // generator; we only use its TextEmbedder, which loads tasks_jni.
        jniLibs.excludes += "**/libmediapipe_tasks_textgenai_jni.so"
    }

    /**
     * Debug builds carry ~120 MB of native LiteRT/MediaPipe libraries for two
     * ABIs. Per-ABI APKs halve the size pushed to a phone over adb, and the
     * universal APK stays available for sharing.
     */
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "x86_64")
            isUniversalApk = true
        }
    }
}

kotlin {
    jvmToolchain(17)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.litertlm.android)
    implementation(libs.mediapipe.tasks.text)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.serialization.json)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
