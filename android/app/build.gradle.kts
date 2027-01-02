plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Підпис релізу: ключ із секрету KNIFE_KEYSTORE_B64 (через KNIFE_KEY_FILE) або локальний android/release.p12,
// пароль – із секрету KNIFE_KEY_PASS у GitHub Actions
val keyFile = System.getenv("KNIFE_KEY_FILE")?.takeIf { it.isNotBlank() }?.let(::file) ?: rootProject.file("release.p12")
val keyPass: String? = System.getenv("KNIFE_KEY_PASS")

// versionCode з android/VERSION: 2.7.2 → 20702. Він росте разом з версією і не залежить від лічильника
// запусків GitHub Actions, який почнеться з 1, якщо workflow перейменувати чи створити заново.
val appVersion = rootProject.file("VERSION").readText().trim()
val appVersionCode = appVersion.split(".").map { it.toInt() }.let { p ->
    require(p.size in 1..3) { "android/VERSION має бути у форматі X.Y.Z: $appVersion" }
    val (major, minor, patch) = (p + listOf(0, 0, 0)).take(3)
    require(minor < 100 && patch < 100) { "android/VERSION: друге й третє число мають бути до 99: $appVersion" }
    major * 10000 + minor * 100 + patch
}

android {
    namespace = "io.github.vlgook.knifeangle"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "io.github.vlgook.knifeangle"
        minSdk = 26
        targetSdk = 35
        versionCode = System.getenv("KNIFE_VERSION_CODE")?.toInt() ?: appVersionCode
        versionName = System.getenv("KNIFE_VERSION_NAME") ?: appVersion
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
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.8.7")
    testImplementation("junit:junit:4.13.2")
    // у звичайних тестах org.json від Android порожній
    testImplementation("org.json:json:20261213")
}
