import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val configuredBackendUrl = providers.gradleProperty("WARDROBE_BACKEND_URL")
    .orElse(providers.environmentVariable("WARDROBE_BACKEND_URL"))
    .orElse("https://ai-wardrobe-assistant-fi8y.onrender.com/")
    .get()
val backendUri = configuredBackendUrl.let { rawUrl ->
    val uri = URI(rawUrl.trim().trimEnd('/') + "/")
    require(uri.scheme in setOf("http", "https") && uri.host != null &&
        uri.userInfo == null && uri.query == null && uri.fragment == null) {
        "WARDROBE_BACKEND_URL must be an HTTP(S) base URL without credentials, query or fragment"
    }
    uri
}

val debugRecommendationMode = providers.gradleProperty("WARDROBE_RECOMMENDATION_MODE").orElse("real")

android {
    namespace = "com.example.anatolii"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.anatolii"
        minSdk = 29
        targetSdk = 37
        versionCode = 6
        versionName = "1.4.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            buildConfigField("String", "BACKEND_URL", "\"$backendUri\"")
            val mode = debugRecommendationMode.get()
            require(mode in setOf("real", "fake")) { "WARDROBE_RECOMMENDATION_MODE must be real or fake." }
            buildConfigField("String", "RECOMMENDATION_MODE", "\"$mode\"")
        }
        release {
            val httpsBackend = backendUri.takeIf { it.scheme == "https" }
            buildConfigField("String", "BACKEND_URL", "\"${httpsBackend ?: ""}\"")
            optimization {
                enable = false
            }
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.retrofit)
    implementation(libs.okhttp)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
