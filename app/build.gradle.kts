import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
    // google-services.json has no client for the side-by-side ".rtest" package
    tasks.matching { it.name.contains("ReleaseTestGoogleServices") }.configureEach { enabled = false }
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}
val managedAiEndpointUrl = (
    providers.gradleProperty("MANAGED_AI_ENDPOINT_URL").orNull
        ?: localProps.getProperty("managedAiEndpointUrl")
        ?: ""
    ).trim().replace("\"", "\\\"")

val privacyPolicyUrl = (
    providers.gradleProperty("PRIVACY_POLICY_URL").orNull
        ?: localProps.getProperty("privacyPolicyUrl")
        ?: "https://videocrew.app/privacy"
    ).trim().replace("\"", "\\\"")

val termsOfServiceUrl = (
    providers.gradleProperty("TERMS_OF_SERVICE_URL").orNull
        ?: localProps.getProperty("termsOfServiceUrl")
        ?: "https://videocrew.app/terms"
    ).trim().replace("\"", "\\\"")

val releaseStoreFilePath = (
    System.getenv("RELEASE_STORE_FILE")
        ?: providers.gradleProperty("RELEASE_STORE_FILE").orNull
        ?: localProps.getProperty("releaseStoreFile")
        ?: ""
    ).trim()
val releaseStorePassword = (
    System.getenv("RELEASE_STORE_PASSWORD")
        ?: providers.gradleProperty("RELEASE_STORE_PASSWORD").orNull
        ?: localProps.getProperty("releaseStorePassword")
        ?: ""
    ).trim()
val releaseKeyAlias = (
    System.getenv("RELEASE_KEY_ALIAS")
        ?: providers.gradleProperty("RELEASE_KEY_ALIAS").orNull
        ?: localProps.getProperty("releaseKeyAlias")
        ?: ""
    ).trim()
val releaseKeyPassword = (
    System.getenv("RELEASE_KEY_PASSWORD")
        ?: providers.gradleProperty("RELEASE_KEY_PASSWORD").orNull
        ?: localProps.getProperty("releaseKeyPassword")
        ?: ""
    ).trim()
val hasReleaseSigning = releaseStoreFilePath.isNotEmpty() &&
    releaseStorePassword.isNotEmpty() &&
    releaseKeyAlias.isNotEmpty() &&
    releaseKeyPassword.isNotEmpty() &&
    rootProject.file(releaseStoreFilePath).exists()

android {
    namespace = "com.uppergrades.videoprodpro"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.uppergrades.videocrew"
        minSdk = 33
        targetSdk = 37
        // Phone uses 100xxx; Wear OS uses 200xxx so Play Console accepts both under the same applicationId
        versionCode = 100005
        versionName = "1.0.4"

        buildConfigField("String", "MANAGED_AI_ENDPOINT_URL", "\"$managedAiEndpointUrl\"")
        buildConfigField("String", "PRIVACY_POLICY_URL", "\"$privacyPolicyUrl\"")
        buildConfigField("String", "TERMS_OF_SERVICE_URL", "\"$termsOfServiceUrl\"")
        // Lets non-Play test builds (debug, releaseTest) flip on the Settings "Pro preview" toggle.
        buildConfigField("boolean", "ALLOW_PRO_PREVIEW", "true")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFilePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            buildConfigField("boolean", "ALLOW_PRO_PREVIEW", "false")
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
        // Release code (shrunk/optimised) installed next to the debug app for on-device
        // smoke tests. Firebase/Play don't know this package, so AI scripts and purchases
        // won't work in it; rendering and everything on-device does.
        create("releaseTest") {
            initWith(getByName("release"))
            buildConfigField("boolean", "ALLOW_PRO_PREVIEW", "true")
            applicationIdSuffix = ".rtest"
            versionNameSuffix = "-rtest"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.play.services.wearable)
    implementation(libs.play.services.auth)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.play.billing.ktx)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.appcheck.playintegrity)
    // Debug builds aren't installed from Play, so Play Integrity can't vouch for them:
    // they use App Check's debug provider (register the logged token in the console).
    debugImplementation(libs.firebase.appcheck.debug)
    implementation(libs.firebase.analytics)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.video)
    implementation(libs.androidx.camera.compose)
    implementation(libs.androidx.concurrent.futures.ktx)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.transformer)
    implementation(libs.androidx.media3.effect)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.mlkit.genai.prompt)
    implementation(libs.mlkit.selfie.segmentation)
    implementation(libs.onnxruntime.android)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
