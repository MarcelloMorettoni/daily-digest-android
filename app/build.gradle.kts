plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.dailydigest.edge"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dailydigest.edge"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        vectorDrawables { useSupportLibrary = true }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
    kotlinOptions {
        jvmTarget = "17"
        // LiteRT-LM 0.13.1 is built with a newer Kotlin (metadata 2.3.0); allow our
        // 2.2.21 toolchain to read it instead of failing the metadata version check.
        freeCompilerArgs += listOf(
            "-Xskip-metadata-version-check",
            "-Xskip-prerelease-check",
        )
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Two side-by-side builds from one codebase: gemma3 (MediaPipe) and gemma4
    // (LiteRT-LM). Distinct applicationIds let both install on the same device.
    flavorDimensions += "model"
    productFlavors {
        create("gemma3") {
            dimension = "model"
            applicationIdSuffix = ".gemma3"
            versionNameSuffix = "-gemma3"
            resValue("string", "app_name", "Daily Digest (G3)")
            buildConfigField("String", "LOCAL_ENGINE_LABEL", "\"Gemma 3 · Google AI Edge\"")
            buildConfigField("String", "DEFAULT_MODEL_NAME", "\"Gemma 3 1B-IT (int4)\"")
            buildConfigField(
                "String", "DEFAULT_MODEL_URL",
                "\"https://huggingface.co/litert-community/Gemma3-1B-IT/resolve/main/gemma3-1b-it-int4.task\"",
            )
        }
        create("gemma4") {
            dimension = "model"
            applicationIdSuffix = ".gemma4"
            versionNameSuffix = "-gemma4"
            resValue("string", "app_name", "Daily Digest (G4)")
            buildConfigField("String", "LOCAL_ENGINE_LABEL", "\"Gemma 4 · LiteRT-LM\"")
            buildConfigField("String", "DEFAULT_MODEL_NAME", "\"Gemma 4 E2B\"")
            buildConfigField(
                "String", "DEFAULT_MODEL_URL",
                "\"https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm\"",
            )
        }
    }

    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.ui.tooling)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.androidx.datastore.preferences)

    // gemma3 flavor: Gemma 3 via Google AI Edge / MediaPipe LLM Inference (.task)
    "gemma3Implementation"(libs.mediapipe.tasks.genai)

    // gemma4 flavor: Gemma 4 via LiteRT-LM (.litertlm)
    "gemma4Implementation"(libs.litertlm.android)

    // On-device LLM: Gemini Nano via AICore (experimental; gated devices).
    // Commented out by default because the artifact is distributed through a
    // restricted channel; enable once you have access. See README.
    // implementation(libs.google.aicore)
}
