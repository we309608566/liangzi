plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }

val previewVersionCode = providers.gradleProperty("previewVersionCode").orElse("1").get().toInt()
// Production APKs remain ARM-only; x86_64 is added solely to the CI emulator smoke build.
val includeEmulatorAbi = providers.gradleProperty("mir2EmulatorSmoke").orNull == "true"

android {
 namespace = "com.ybmir2.preview"
 compileSdk = 34
 ndkVersion = "26.1.10909125"
 defaultConfig {
  applicationId = "com.ybmir2.preview"; minSdk = 24; targetSdk = 34
  versionCode = previewVersionCode; versionName = "0.1.$previewVersionCode"
  ndk {
   abiFilters += listOf("arm64-v8a", "armeabi-v7a")
   if (includeEmulatorAbi) abiFilters += listOf("x86_64")
  }
  externalNativeBuild { cmake { cppFlags += "-std=c++17"; arguments += "-DANDROID_STL=c++_shared" } }
 }
 signingConfigs {
  create("preview") {
   storeFile = file("preview-debug.keystore")
   storePassword = "android"
   keyAlias = "mir2preview"
   keyPassword = "android"
  }
 }
 buildFeatures { prefab = true; buildConfig = true }
 buildTypes {
  getByName("debug") { signingConfig = signingConfigs.getByName("preview") }
  release { isMinifyEnabled = false; signingConfig = signingConfigs.getByName("preview") }
 }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
 externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "3.22.1" } }
}
dependencies {
 implementation("androidx.core:core-ktx:1.12.0")
 implementation("androidx.appcompat:appcompat:1.6.1")
 // Official published AGDK Swappy artifact (Prefab package: games-frame-pacing).
 implementation("androidx.games:games-frame-pacing:2.1.3")
 testImplementation("junit:junit:4.13.2")
}
