plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ir.gov.mcls.bazresikar"
    compileSdk = 35

    defaultConfig {
        applicationId = "ir.gov.mcls.bazresikar"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }
}
