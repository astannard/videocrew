import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}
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
    namespace = "com.uppergrades.videoprodpro.wear"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        // Must match the phone app's applicationId for Wearable Data Layer pairing
        applicationId = "com.uppergrades.videocrew"
        minSdk = 30
        targetSdk = 37
        // Wear OS uses 200xxx so Play Console accepts both Phone (100xxx) and Wear bundles
        versionCode = 200002
        versionName = "1.0.1"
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
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.coroutines.play.services)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.androidx.wear.compose.material3)
    implementation(libs.androidx.wear.compose.foundation)
    implementation(libs.androidx.wear.compose.navigation3)
    implementation(libs.androidx.wear.compose.ui.tooling)
    implementation(libs.androidx.wear.ongoing)
    implementation(libs.androidx.concurrent.futures.ktx)
    implementation(libs.androidx.wear.remote.interactions)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)

    implementation(libs.kotlinx.serialization.json)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
}
