plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.example.fcc.integrity"
  compileSdk { version = release(36) { minorApiLevel = 1 } }
  defaultConfig { minSdk = 24 }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
}

dependencies {
  api(libs.okhttp)
  testImplementation(libs.junit)
}
