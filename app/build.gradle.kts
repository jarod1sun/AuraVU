plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.auravu.meter"
    compileSdk = 35
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "com.auravu.meter"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "1.2.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Use a fixed keystore across local builds and GitHub Actions so future APK updates
    // always share the same signing certificate and install cleanly as in-place upgrades.
    // Optional env vars (AURAVU_KEYSTORE_PATH, AURAVU_STORE_PASSWORD, AURAVU_KEY_ALIAS,
    // AURAVU_KEY_PASSWORD) can override this with a private release keystore if desired.
    val customKeystorePath = System.getenv("AURAVU_KEYSTORE_PATH")
    val signingFile = if (!customKeystorePath.isNullOrBlank()) {
        file(customKeystorePath)
    } else {
        file("signing/auravu-debug.jks")
    }
    val signingStorePass = System.getenv("AURAVU_STORE_PASSWORD") ?: "android"
    val signingAlias = System.getenv("AURAVU_KEY_ALIAS") ?: "auravu_debug"
    val signingKeyPass = System.getenv("AURAVU_KEY_PASSWORD") ?: "android"

    signingConfigs {
        getByName("debug") {
            storeFile = signingFile
            storePassword = signingStorePass
            keyAlias = signingAlias
            keyPassword = signingKeyPass
        }
        create("stableRelease") {
            storeFile = signingFile
            storePassword = signingStorePass
            keyAlias = signingAlias
            keyPassword = signingKeyPass
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("stableRelease")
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

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    testImplementation("junit:junit:4.13.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
