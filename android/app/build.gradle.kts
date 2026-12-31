plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Підпис релізу: ключ android/release.p12, пароль – із секрету KNIFE_KEY_PASS у GitHub Actions
val keyFile = rootProject.file("release.p12")
val keyPass: String? = System.getenv("KNIFE_KEY_PASS")

android {
    namespace = "io.github.vlgook.knifeangle"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.vlgook.knifeangle"
        minSdk = 26
        targetSdk = 35
        versionCode = (System.getenv("KNIFE_VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("KNIFE_VERSION_NAME") ?: "1.0.0"
    }

    signingConfigs {
        if (keyFile.exists() && !keyPass.isNullOrEmpty()) {
            create("release") {
                storeFile = keyFile
                storePassword = keyPass
                keyAlias = "knife"
                keyPassword = keyPass
                storeType = "PKCS12"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.8.7")
    testImplementation("junit:junit:4.13.2")
}
