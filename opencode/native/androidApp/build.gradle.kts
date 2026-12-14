import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

plugins {
    id("oc.android.library")
    alias(libs.plugins.compose.compiler)
}

// Keep the original namespace for R, Metro and JNI. Only FCC owns the APK.
android {
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    defaultConfig {
        consumerProguardFiles("release-rules.pro")
        val code = providers.environmentVariable("FCC_RELEASE_VERSION_CODE").orElse("1").get().toInt()
        val name = providers.environmentVariable("FCC_RELEASE_VERSION_NAME").orElse("1.0").get()
        require(code > 0 && name.none { it.code < 32 })
        buildConfigField("int", "VERSION_CODE", code.toString())
        buildConfigField("String", "VERSION_NAME", "\"" + name.replace("\\", "\\\\").replace("\"", "\\\"") + "\"")
        buildConfigField("String", "FLAVOR", "\"fcc\"")
        // Embedded in FCC: OpenCode's GitHub update feed and release signer do not own this APK.
        buildConfigField("boolean", "FCC_EMBEDDED_OC", "true")
        buildConfigField("int", "PHONE_SERVER_PORT", "4098")
        buildConfigField("long", "AGENT_INSTALL_MIN_FREE_BYTES", "0L")
        buildConfigField("String", "UMAMI_URL", "\"\"")
        buildConfigField("String", "UMAMI_WEBSITE", "\"\"")
    }
}

tasks.withType<KotlinJvmCompile>().configureEach { compilerOptions.jvmTarget.set(JvmTarget.JVM_17) }

dependencies {
    api(project(":android:linux"))
    api(project(":feature:chat"))
    api(project(":feature:chats"))
    api(project(":feature:settings"))
    // One line per shipped module (plan 03 §20.1: the coordinator adds each at merge). Metro merges
    // every
    // contribution on this classpath into AndroidAppGraph.
    listOf(
            ":core:common",
            ":core:security",
            ":core:model",
            ":core:domain",
            ":engine:connection",
            ":engine:transcript",
            ":ui:design",
            ":ui:words",
            ":ui:routes",
            ":ui:kit",
            ":ui:shell",

            ":feature:chat-composer",
            ":feature:servers",
            ":feature:setupassistant",
            ":core:data",
            ":core:net",
            ":protocol:oc2",
            ":engine:profiles",
            ":engine:composer",
            ":engine:media",
            ":android:media",
            ":android:platform", // server editor: fixed-package Tailscale handoff and package
            // visibility
            ":engine:agents",
            ":engine:delivery",
            ":engine:requests",
            ":engine:attention", // Native watched-server Inbox and explicit monitoring consent.
            ":ui:kit-chat",
            ":ui:kit-content",
            ":feature:capabilities",
            ":feature:onboarding",
            ":engine:settings",
            ":engine:analytics",
            ":engine:diagnostics",
            ":android:platform", // SEC: the adopted category-only native crash handler/store
            ":android:notifications",
            ":android:platform", // ANDR: real default-network tracker for consented monitors
            ":android:background", // BUILD-ANDROID-BG-PLATFORM: live mode, pause, sign-in lease
            ":android:migration",
            ":engine:migration",
            ":feature:gate",
            ":protocol:paseo",
            ":protocol:codex", // BUILD-PROTOCOLS: Codex app-server backend
            ":feature:computer", // BUILD-PROTOCOLS: Settings › Agents › a computer (update, import)
            ":feature:agents",
            ":engine:runtime",
            ":feature:phone",
            ":feature:linux",
            ":feature:setup", // BUILD-RUNTIME-B: Set up OpenCode on this phone
            ":engine:git",
            ":feature:git",
            ":engine:updates", // P12-PLATFORM: in-app update notice
            ":feature:updates", // P12-PLATFORM: Updates page
            ":feature:background", // BUILD-ANDROID-BG-PLATFORM: Settings › Background
            ":android:platform", // Android share chooser and activity ports
            ":engine:entry", // B-ANDR-072: exact-shape opencode-mobile:// link parser
            ":android:tiles", // P12-PLATFORM: QS tiles, shortcuts, share, update installer
            ":android:widgets", // P12-PLATFORM: home-screen widgets
            ":android:platform",
            ":feature:preview", // PREVIEW-QR
            ":android:webview", // PREVIEW-QR
            ":android:camera", // PREVIEW-QR (pairing scanner)
            ":feature:prompts",
            ":engine:schedules",
            ":android:schedules",
            ":feature:schedules",
            ":engine:cards", // P12-CHAT-CARDS
            ":engine:files",
            ":feature:files",
            ":feature:search",
            ":feature:usage",
            ":feature:projects",
            ":engine:review",
            ":feature:review",
            ":engine:voice",
            ":android:voice",
            ":feature:voice",
            ":engine:linuxsetup", // P12-BUILD-RUNTIME-C: the phone setup engine
            ":engine:setupscripts", // P12-BUILD-RUNTIME-C: the setup prelude the job scripts run
            // under
            ":engine:lifecycle", // P12-BUILD-RUNTIME-C: this-phone mark and lifecycle rules
            ":feature:phonesetup", // P12-BUILD-RUNTIME-C: Set up OpenCode on this phone
            ":feature:diagnostics", // BUILD-DIAGNOSTICS-ATTENTION
            ":feature:devservices", // BUILD-RUNTIME-A: Development services (saved commands, dev
            // servers found)
            ":engine:integrations-host",
            ":engine:integrations-catalog",
            ":engine:integrations-quota",
            ":engine:integrations-usage", // P12-BUILD-INTEGRATIONS-B: Usage › Plans engine
            ":engine:setupassist",
            ":feature:integrations",
            ":engine:project-terminal",
            ":android:terminal",
            ":feature:terminal",
            ":feature:plans", // P12-BUILD-INTEGRATIONS-B: Usage › Plans
            ":engine:integrations-catalog",
            ":feature:integrations-catalog",
            ":feature:setupreview",
            ":feature:agenttools",
            ":feature:widgetactions",
            ":feature:monitor",
            ":protocol:codex",
            ":feature:codexprobe",
            ":feature:handoff",
            ":android:terminal",
            ":engine:integrations-quota",
            ":engine:setupassist",
            ":engine:factsbook", // s23-factsbook: FactsBook memory pages
            ":feature:factsbook",
            ":engine:team", // s23-team: AI Team
            ":feature:team",
        )
        .forEach { implementation(project(it)) }
    implementation(platform(libs.firebase.bom))
    // B-180/B-190: :androidApp only; see telemetry/FirebaseTelemetryVendor. Performance is the SDK alone (never the plugin).
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.perf)
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.runtime)
    implementation(libs.compose.ui)
    // getString outside composition: LinuxWiring's job notice words, SettingsWiring's
    // shareAppMessage; P6's proof too.
    implementation(libs.compose.resources)
    // IncomingShareNotice (main) lays out with Box; debug and benchmark had it, release did not compile (B-133).
    implementation(libs.compose.foundation)
    implementation(libs.metrox.viewmodel.compose)
    implementation(libs.kotlinx.io.core) // Real app-private draft payload vault.
    implementation(
        libs.camerax.core
    ) // PREVIEW-QR: the scanner wiring hands CameraX's SurfaceRequest to a TextureView.
}
