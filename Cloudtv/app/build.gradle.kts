import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

fun propOrEnv(name: String, env: String): String? =
    providers.gradleProperty(name).orNull ?: providers.environmentVariable(env).orNull

android {
    namespace = "co.cloudtv.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "co.cloudtv.app"
        minSdk = 24
        targetSdk = 35
        // The published co.cloudtv.app app ships versionCode 41 (versionName 4.1.0, see the
        // previous native-android build config). Never lower versionCode on an update of the
        // same applicationId, so the clean rebuild resumes above the released build.
        versionCode = 52
        versionName = "5.2.0"
        resourceConfigurations += listOf("en", "ar")

        // The existing CLOUDTV CMS gateway and its public publishable key (the same values
        // the CMS web client ships); overridable per environment without touching code.
        buildConfigField(
            "String",
            "CLOUDTV_API_BASE_URL",
            "\"${propOrEnv("cloudtv.apiBaseUrl", "CLOUDTV_API_BASE_URL")
                ?: "https://c--a01aed30-0b20-4beb-b95d-a872f9a32a0b-prod.lovable.cloud/"}\"",
        )
        buildConfigField(
            "String",
            "CLOUDTV_PUBLISHABLE_KEY",
            "\"${propOrEnv("cloudtv.publishableKey", "CLOUDTV_PUBLISHABLE_KEY")
                ?: "sb_publishable_nwuH7oRgN__lqTNehBeiZQ_3ZuF2atT"}\"",
        )
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        // Stable debug key checked into the repository so every published debug APK keeps the
        // same signature and installs as an update over the previous debug build.
        getByName("debug") {
            storeFile = rootProject.file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            // Same applicationId and versionName as release (no ".debug" / "-debug"
            // suffix): a debug build updates the installed CLOUDTV app as 5.2.0 (52)
            // instead of adding a second icon. Updating an existing install still
            // requires the same signing key.
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")

            // Release signing is supplied from the outside (gradle.properties or CI secrets):
            // cloudtv.release.storeFile / storePassword / keyAlias / keyPassword.
            // No signing material ever lives in this repository.
            val storeFile = propOrEnv("cloudtv.release.storeFile", "CLOUDTV_RELEASE_STORE_FILE")
            val storePassword = propOrEnv("cloudtv.release.storePassword", "CLOUDTV_RELEASE_STORE_PASSWORD")
            val keyAlias = propOrEnv("cloudtv.release.keyAlias", "CLOUDTV_RELEASE_KEY_ALIAS")
            val keyPassword = propOrEnv("cloudtv.release.keyPassword", "CLOUDTV_RELEASE_KEY_PASSWORD")
            if (storeFile != null && storePassword != null && keyAlias != null && keyPassword != null) {
                signingConfig = signingConfigs.create("release") {
                    this.storeFile = file(storeFile)
                    this.storePassword = storePassword
                    this.keyAlias = keyAlias
                    this.keyPassword = keyPassword
                }
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/DEPENDENCIES"
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.isReturnDefaultValues = true
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
        warningsAsErrors = false
        disable += setOf(
            "AndroidGradlePluginVersion",
            "GradleDependency",
            "OldTargetApi",
            "NewerVersionAvailable",
            "MissingTvBanner",
            "UnsupportedChromeOsCameraSystemFeature",
        )
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.ui)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coil.compose)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.truth)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
