import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import org.gradle.process.ExecOperations
import javax.inject.Inject

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

fun javaBuildString(value: String): String {
  require(value.none { it.code < 32 }) { "Build configuration values must not contain control characters" }
  return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}

// Only the review source set consumes the API 26 library. Keep the shipping variants unchanged.
val openCodeReview = providers.gradleProperty("fccOpenCodeReview").orNull == "true"

android {
  if (openCodeReview) {
    buildTypes.getByName("debug").buildConfigField("boolean", "FCC_EMBEDDED_OC", "true")
    sourceSets.getByName("debug") {
      java.srcDir("src/opencode/java")
      manifest.srcFile("src/opencode/AndroidManifest.xml")
    }
  }
  namespace = "com.example"
  ndkVersion = "27.2.12479018"
  compileSdk { version = release(if (openCodeReview) 37 else 36) { minorApiLevel = 1 } }

  defaultConfig {
    ndk {
      abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
    }
    applicationId = "com.aistudio.freeclaudecode.qx7mwp"
    minSdk = 24
    targetSdk = 28
    val releaseCode = providers.environmentVariable("FCC_RELEASE_VERSION_CODE").orNull
    versionCode = releaseCode?.let {
      requireNotNull(it.toIntOrNull()?.takeIf { code -> code > 0 }) { "Invalid FCC_RELEASE_VERSION_CODE" }
    } ?: 1
    versionName = providers.environmentVariable("FCC_RELEASE_VERSION_NAME").orElse("1.0").get()

    val updateOrigin = providers.environmentVariable("FCC_UPDATE_BASE_URL").orElse("").get()
    val updatePin = providers.environmentVariable("FCC_UPDATE_PUBLIC_KEY").orElse("").get()
    require(updateOrigin.isBlank() == updatePin.isBlank()) { "Configure both updater values or neither" }
    buildConfigField("boolean", "FCC_EMBEDDED_OC", "false")
    buildConfigField("String", "FCC_UPDATE_BASE_URL", javaBuildString(updateOrigin))
    buildConfigField("String", "FCC_UPDATE_PUBLIC_KEY", javaBuildString(updatePin))

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  lint {
    // Direct APK distribution: keep the Play target requirement visible without blocking release.
    warning += "ExpiredTargetSdkVersion"
  }

  compileOptions {
    isCoreLibraryDesugaringEnabled = true
    sourceCompatibility = if (openCodeReview) JavaVersion.VERSION_17 else JavaVersion.VERSION_11
    targetCompatibility = if (openCodeReview) JavaVersion.VERSION_17 else JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
    aidl = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
  packaging {
    jniLibs {
      useLegacyPackaging = true
      if (openCodeReview) {
        keepDebugSymbols += "**/libaiteam_*.so"
        excludes += listOf("**/libsherpa-onnx-c-api.so", "**/libsherpa-onnx-cxx-api.so")
      }
      keepDebugSymbols += setOf("**/libfcc_git.so", "**/libfcc_git_remote_http.so")
    }
    resources {
      excludes += setOf(
        "META-INF/INDEX.LIST",
        "META-INF/io.netty.versions.properties"
      )
    }
  }
}

abstract class PrepareFccGitRuntime : DefaultTask() {
  @get:InputFile abstract val buildScript: RegularFileProperty
  @get:InputFile abstract val packageScript: RegularFileProperty
  @get:Input abstract val ndkRevision: Property<String>
  @get:Internal abstract val ndkDirectory: DirectoryProperty
  @get:Optional @get:InputDirectory abstract val prebuiltDirectory: DirectoryProperty
  @get:OutputDirectory abstract val nativeOutput: DirectoryProperty
  @get:OutputDirectory abstract val assetOutput: DirectoryProperty
  @get:Inject abstract val execOperations: ExecOperations

  @TaskAction
  fun prepare() {
    execOperations.exec {
      commandLine("bash", packageScript.get().asFile.absolutePath,
        nativeOutput.get().asFile.absolutePath, assetOutput.get().asFile.absolutePath)
      val prebuilt = prebuiltDirectory.orNull?.asFile
      if (prebuilt == null) environment("ANDROID_NDK_HOME", ndkDirectory.get().asFile.absolutePath)
      environment("FCC_GIT_RUNTIME_PREBUILT_DIR", prebuilt?.absolutePath.orEmpty())
    }
  }
}

androidComponents.onVariants { variant ->
  val prepare = tasks.register<PrepareFccGitRuntime>(
    "prepare${variant.name.replaceFirstChar { it.uppercaseChar() }}FccGitRuntime"
  ) {
    buildScript.set(rootProject.layout.projectDirectory.file("tools/git-runtime/build.sh"))
    packageScript.set(rootProject.layout.projectDirectory.file("tools/git-runtime/package-apk.sh"))
    ndkRevision.set("27.2.12479018")
    val prebuilt = providers.environmentVariable("FCC_GIT_RUNTIME_PREBUILT_DIR")
      .filter { it.isNotBlank() }
    if (prebuilt.isPresent) {
      prebuiltDirectory.set(layout.dir(prebuilt.map { file(it) }))
    } else {
      ndkDirectory.set(androidComponents.sdkComponents.ndkDirectory)
    }
  }
  variant.sources.jniLibs?.addGeneratedSourceDirectory(prepare, PrepareFccGitRuntime::nativeOutput)
  variant.sources.assets?.addGeneratedSourceDirectory(prepare, PrepareFccGitRuntime::assetOutput)
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
if (openCodeReview) {
  apply(from = rootProject.file("opencode/termux.gradle.kts"))
  androidComponents.beforeVariants(androidComponents.selector().withBuildType("debug")) {
    it.minSdk = 26
  }
}

dependencies {
  if (openCodeReview) add("debugImplementation", "com.example.fcc:opencode:5b3fd174")
  implementation(project(":fcc-updater"))
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.ktor.server.core)
  implementation(libs.ktor.server.cio)
  implementation(libs.shizuku.api)
  implementation(libs.shizuku.provider)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  implementation(libs.okhttp)
  implementation("com.google.re2j:re2j:1.8")
  implementation("org.jsoup:jsoup:1.24.1")
  coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.5")
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
