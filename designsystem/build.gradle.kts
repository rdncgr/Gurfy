// Tasarım sistemi: renkler, boşluklar, köşeler, yazı, hareket ve tema (GurfyTheme).
// İki uygulama da :shared üzerinden kullanır. Ekranlar görünüm sabiti (Color(0x…), elle dp) yazmaz, buradan alır.
plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.rdncgr.gurfy.design"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    api(platform("androidx.compose:compose-bom:2026.03.01"))
    api("androidx.core:core-ktx:1.15.0")
    api("androidx.compose.ui:ui")
    api("androidx.compose.foundation:foundation")
    api("androidx.compose.material3:material3")
    api("androidx.compose.material:material-icons-extended") // Pause yalnızca genişletilmiş pakette; R8 kullanılmayanları atar
    // Stilsiz bileşenler (kaydırıcı, düğme, menü): görünüm tamamen bizim, Material'in görünümü yok. MIT lisans.
    api("com.composables:composeunstyled:1.49.9")
    // Vektör animasyonlar (res/raw/*.json). Apache-2.0.
    api("com.airbnb.android:lottie-compose:6.7.1")
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        freeCompilerArgs.add("-opt-in=androidx.compose.material3.ExperimentalMaterial3Api")
    }
}
