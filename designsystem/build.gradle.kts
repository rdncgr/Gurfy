// Tasarım sistemi: renkler, boşluklar, köşeler, yazı, hareket ve tema (GurfyTheme).
// İki uygulama da :shared üzerinden kullanır. Ekranlar görünüm sabiti (Color(0x…), elle dp) yazmaz, buradan alır.
plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.rdncgr.gurfy.design"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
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
    }
}

dependencies {
    api(platform("androidx.compose:compose-bom:2024.12.01"))
    api("androidx.core:core-ktx:1.15.0")
    api("androidx.compose.ui:ui")
    api("androidx.compose.foundation:foundation")
    api("androidx.compose.material3:material3")
}
