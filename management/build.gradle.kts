import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.android)
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "com.koms.management"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.koms.management"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    val keystorePropertiesFile = rootProject.file("keystore.properties")
    val keystoreProperties = Properties().apply {
        if (keystorePropertiesFile.exists()) {
            keystorePropertiesFile.inputStream().use { load(it) }
        }
    }
    val hasReleaseSigning = keystorePropertiesFile.exists() &&
        !keystoreProperties.getProperty("storeFile").isNullOrBlank()

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    flavorDimensions += "environment"
    productFlavors {
        create("development") {
            dimension = "environment"
            isDefault = true
            val devUrl = (project.findProperty("DEV_API_BASE_URL") as? String)
                ?.takeIf { it.isNotBlank() }
                ?: "http://10.0.2.2:3000/api/v1/"
            buildConfigField("String", "API_BASE_URL", "\"$devUrl\"")
            buildConfigField("String", "APP_ENVIRONMENT", "\"development\"")
        }
        create("staging") {
            dimension = "environment"
            val stagingUrl = (project.findProperty("STAGING_API_BASE_URL") as? String)
                ?.takeIf { it.isNotBlank() }
                ?: System.getenv("STAGING_API_BASE_URL")?.takeIf { it.isNotBlank() }
                ?: "https://koms-api-staging.onrender.com/api/v1/"
            buildConfigField("String", "API_BASE_URL", "\"$stagingUrl\"")
            buildConfigField("String", "APP_ENVIRONMENT", "\"staging\"")
        }
        create("production") {
            dimension = "environment"
            val prodUrl = (project.findProperty("PRODUCTION_API_BASE_URL") as? String)
                ?.takeIf { it.isNotBlank() }
                ?: System.getenv("PRODUCTION_API_BASE_URL")?.takeIf { it.isNotBlank() }
                ?: "https://koms.onrender.com/api/v1/"
            buildConfigField("String", "API_BASE_URL", "\"$prodUrl\"")
            buildConfigField("String", "APP_ENVIRONMENT", "\"production\"")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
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
}

dependencies {
    implementation(project(":core"))

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
