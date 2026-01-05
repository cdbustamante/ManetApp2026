plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    // Si esta línea te da error en rojo, cámbiala por: id("org.jetbrains.kotlin.plugin.compose") version "2.0.0"
    // pero si usas Android Studio Koala/Ladybug, déjala así:
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "edu.espe.manetapp1"
    compileSdk = 35

    defaultConfig {
        applicationId = "edu.espe.manetapp1"
        minSdk = 26 // Android 8.0 (Perfecto para BLE)
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    // --- CORE (Mantenemos libs si vienen por defecto) ---
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)

    // --- MANET LIBRARIES (TESIS) ---
    // Ponemos las versiones explícitas para evitar error de "libs not found"

    // 1. Navegación
    implementation("androidx.navigation:navigation-compose:2.8.0")

    // 2. ViewModels
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.0")

    // 3. GSON (Para convertir tus paquetes a JSON)
    implementation("com.google.code.gson:gson:2.10.1")

    implementation("com.google.android.material:material:1.12.0")

    // --- TESTING ---
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}