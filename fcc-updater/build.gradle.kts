plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.example.fcc.updater"
  compileSdk { version = release(37) { minorApiLevel = 1 } }
  defaultConfig { minSdk = 26 }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
}

dependencies {
  api(project(":fcc-integrity"))
  api(libs.okhttp)
  api(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.androidx.core.ktx)
  implementation(libs.kotlinx.serialization.json)
  testImplementation(libs.junit)
  testImplementation(libs.robolectric)
}
