plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// CI may override these with -PVERSION_CODE and -PVERSION_NAME.
// Local builds stay aligned with the next release instead of falling back to 0.1.
val appVersionCode = providers.gradleProperty("VERSION_CODE")
    .orNull?.toIntOrNull() ?: 2
val appVersionName = providers.gradleProperty("VERSION_NAME")
    .orNull?.takeIf { it.isNotBlank() } ?: "1.0.2"

android {
    namespace = "com.amelia.hologram"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.amelia.hologram"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}
