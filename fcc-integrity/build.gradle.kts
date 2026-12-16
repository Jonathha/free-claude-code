plugins {
  alias(libs.plugins.android.library)
}

android {
  namespace = "com.example.fcc.integrity"
  compileSdk { version = release(37) { minorApiLevel = 1 } }
  defaultConfig { minSdk = 26 }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
}

dependencies {
  api(libs.okhttp)
  testImplementation(libs.junit)
}
