plugins { id("com.android.application"); id("org.jetbrains.kotlin.plugin.compose") }
android {
 namespace = "com.hyperliquid.module"
 compileSdk { version = release(37) { minorApiLevel = 2 } }
 buildFeatures { compose = true }
 defaultConfig { applicationId = "com.hyperliquid.module"; minSdk = 37; targetSdk = 37; versionCode = 71; versionName = "0.6.16-experimental"; testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 buildTypes { release { isMinifyEnabled = false } }
}
dependencies {
 compileOnly("io.github.libxposed:api:102.0.0")
 implementation("top.yukonga.miuix.kmp:miuix-ui:0.9.5-rc05")
 implementation("top.yukonga.miuix.kmp:miuix-preference:0.9.5-rc05")
 implementation("top.yukonga.miuix.kmp:miuix-glass:0.9.5-rc05")
 implementation("top.yukonga.miuix.kmp:miuix-icons-symbol:0.9.5-rc05")
 implementation("androidx.activity:activity-compose:1.13.0")
 testImplementation("junit:junit:4.13.2")
}
