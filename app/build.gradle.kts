plugins { id("com.android.application"); id("org.jetbrains.kotlin.plugin.compose") }

val releaseSigning = listOf("ANDROID_KEYSTORE_PATH", "ANDROID_KEYSTORE_PASSWORD", "ANDROID_KEY_ALIAS", "ANDROID_KEY_PASSWORD")
    .associateWith { providers.environmentVariable(it).orNull }
val signingReady = releaseSigning.values.all { !it.isNullOrBlank() }
val validateReleaseSigning = tasks.register("validateReleaseSigning") {
 doLast {
  check(signingReady) { "Release signing requires ANDROID_KEYSTORE_PATH, ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS and ANDROID_KEY_PASSWORD." }
  check(file(releaseSigning.getValue("ANDROID_KEYSTORE_PATH")!!).isFile) { "Release keystore does not exist." }
 }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(validateReleaseSigning) }
android {
 namespace = "com.hyperliquid.module"
 compileSdk { version = release(37) { minorApiLevel = 2 } }
 buildFeatures { compose = true }
 defaultConfig {
  applicationId = "com.hyperliquid.module"; minSdk = 37; targetSdk = 37
  versionCode = providers.gradleProperty("hyperliquidVersionCode").get().toInt().also { require(it in 1..2100000000) }
  versionName = providers.gradleProperty("hyperliquidVersionName").get().also { require(it.isNotBlank()) }
  testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
 }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 signingConfigs {
  if (signingReady) create("release") {
   storeFile = file(releaseSigning.getValue("ANDROID_KEYSTORE_PATH")!!)
   storePassword = releaseSigning.getValue("ANDROID_KEYSTORE_PASSWORD")
   keyAlias = releaseSigning.getValue("ANDROID_KEY_ALIAS")
   keyPassword = releaseSigning.getValue("ANDROID_KEY_PASSWORD")
  }
 }
 buildTypes { release {
  isMinifyEnabled = false
  if (signingReady) signingConfig = signingConfigs.getByName("release")
 } }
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
