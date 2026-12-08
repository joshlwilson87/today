plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android { namespace = "com.today.reminders"; compileSdk = 35
 defaultConfig { applicationId = "com.today.reminders"; minSdk = 26; targetSdk = 35; versionCode = 6; versionName = "0.6" }
 buildFeatures { compose = true }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation("androidx.activity:activity-compose:1.10.1"); implementation(platform("androidx.compose:compose-bom:2025.02.00")); implementation("androidx.compose.material3:material3"); implementation("androidx.compose.ui:ui") }

dependencies { testImplementation("junit:junit:4.13.2") }

// Firebase is initialized explicitly only when sharing is configured.
dependencies {
 implementation(platform("com.google.firebase:firebase-bom:33.10.0"))
 implementation("com.google.firebase:firebase-auth")
 implementation("com.google.firebase:firebase-firestore")
 implementation("androidx.work:work-runtime-ktx:2.10.0")
}

dependencies { implementation("com.google.zxing:core:3.5.3"); implementation("com.google.android.gms:play-services-code-scanner:16.1.0") }

// Real JSON implementation for local JVM protocol tests, not packaged in Android APK.
dependencies { testImplementation("org.json:json:20240303") }
