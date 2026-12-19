plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Sabit imza: GitHub Actions, Ali'nin olusturdugu anahtari
// ortam degiskenleriyle verir. Degiskenler yoksa (yerel
// derleme) debug imzasi kullanilir, derleme kirilmaz.
val keystoreDosyasi = System.getenv("KEYSTORE_FILE")
val keystoreSifresi = System.getenv("KEYSTORE_PASSWORD")
val anahtarAdi = System.getenv("KEY_ALIAS") ?: "dostyeri"
val anahtarSifresi = System.getenv("KEY_PASSWORD") ?: keystoreSifresi
val sabitImzaVar = !keystoreDosyasi.isNullOrBlank() &&
    !keystoreSifresi.isNullOrBlank() &&
    !anahtarSifresi.isNullOrBlank() &&
    file(keystoreDosyasi ?: "").exists()

android {
    namespace = "com.example.ircstemci"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.ircstemci"
        minSdk = 24
        targetSdk = 34
        versionCode = 13
        versionName = "2.2"
    }

    signingConfigs {
        if (sabitImzaVar) {
            create("release") {
                storeFile = file(keystoreDosyasi!!)
                storePassword = keystoreSifresi
                keyAlias = anahtarAdi
                keyPassword = anahtarSifresi
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        release {
            // Dagitilan APK debuggable olmasin: USB erisimi olan
            // biri uygulama verisini okuyamasin. Imza, ortam
            // degiskenleri varsa sabit anahtarla atilir; boylece
            // her surum ayni imzayi tasir ve ustune kurulabilir.
            // Degiskenler yoksa debug imzasi, minify kapali kalir.
            isDebuggable = false
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = if (sabitImzaVar) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.4")
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
