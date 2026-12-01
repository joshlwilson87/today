plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android { namespace = "com.today.reminders"; compileSdk = 35
 defaultConfig { applicationId = "com.today.reminders"; minSdk = 26; targetSdk = 35; versionCode = 6; versionName = "0.6" }
 buildFeatures { compose = true }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation("androidx.activity:activity-compose:1.10.1"); implementation(platform("androidx.compose:compose-bom:2025.02.00")); implementation("androidx.compose.material3:material3"); implementation("androidx.compose.ui:ui") }

dependencies { testImplementation("junit:junit:4.13.2") }
