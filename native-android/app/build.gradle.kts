import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

fun String.ensureTrailingSlash(): String = if (endsWith("/")) this else "$this/"

fun propOrEnv(name: String, env: String, default: String): String {
    val value = providers.gradleProperty(name).orNull
        ?: providers.environmentVariable(env).orNull
        ?: default
    return value.replace("\\", "\\\\").replace("\"", "\\\"")
}

val cloudTvApiBaseUrl = propOrEnv(
    "cloudtv.apiBaseUrl",
    "CLOUDTV_API_BASE_URL",
    "https://c--a01aed30-0b20-4beb-b95d-a872f9a32a0b-prod.lovable.cloud/",
).ensureTrailingSlash()

val cloudTvPublishableKey = propOrEnv(
    "cloudtv.publishableKey",
    "CLOUDTV_PUBLISHABLE_KEY",
    "sb_publishable_nwuH7oRgN__lqTNehBeiZQ_3ZuF2atT",
)

// Firebase client identifiers preserved from the published co.cloudtv.app Flutter APK
// (Google/Firebase Android client configuration, not server secrets). They can be overridden
// with Gradle properties or environment variables as documented in the README.
val firebaseAppId = propOrEnv(
    "cloudtv.firebase.appId",
    "CLOUDTV_FIREBASE_APP_ID",
    "1:994968596759:android:ed9cd5c8f6b87579ebc752",
)
val firebaseApiKey = propOrEnv(
    "cloudtv.firebase.apiKey",
    "CLOUDTV_FIREBASE_API_KEY",
    "AIzaSyAbwB9_RrqXgDSOyazx10D56LF35WNje0Q",
)
val firebaseProjectId = propOrEnv("cloudtv.firebase.projectId", "CLOUDTV_FIREBASE_PROJECT_ID", "cloudtv-co")
val firebaseSenderId = propOrEnv("cloudtv.firebase.senderId", "CLOUDTV_FIREBASE_SENDER_ID", "994968596759")
val firebaseStorageBucket = propOrEnv(
    "cloudtv.firebase.storageBucket",
    "CLOUDTV_FIREBASE_STORAGE_BUCKET",
    "cloudtv-co.firebasestorage.app",
)

android {
    namespace = "co.cloudtv.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "co.cloudtv.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 20
        versionName = "2.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true

        buildConfigField("String", "CLOUDTV_API_BASE_URL", "\"$cloudTvApiBaseUrl\"")
        buildConfigField("String", "CLOUDTV_PUBLISHABLE_KEY", "\"$cloudTvPublishableKey\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"$firebaseAppId\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"$firebaseApiKey\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"$firebaseProjectId\"")
        buildConfigField("String", "FIREBASE_SENDER_ID", "\"$firebaseSenderId\"")
        buildConfigField("String", "FIREBASE_STORAGE_BUCKET", "\"$firebaseStorageBucket\"")
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")

            val storeFile = providers.gradleProperty("cloudtv.release.storeFile").orNull
            val storePassword = providers.gradleProperty("cloudtv.release.storePassword").orNull
            val keyAlias = providers.gradleProperty("cloudtv.release.keyAlias").orNull
            val keyPassword = providers.gradleProperty("cloudtv.release.keyPassword").orNull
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
        disable += setOf("AndroidGradlePluginVersion", "GradleDependency", "OldTargetApi", "NewerVersionAvailable")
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
    implementation(libs.androidx.tv.material)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.exoplayer.dash)
    implementation(libs.androidx.media3.ui)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.truth)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// Generates the Android TV / Google TV home-screen banner (320 x 180 px, xhdpi) from
// the official CLOUDTV brand assets. Kept at build time so the repo carries no binary
// build output and every build gets the same banner.
val generatedResDir = layout.buildDirectory.dir("generated/cloudtvRes")
val generateTvBanner by tasks.registering {
    val mark = layout.projectDirectory.file("src/main/res/drawable-nodpi/ic_cloudtv_mark.png").asFile
    val outputDir = generatedResDir
    inputs.file(mark)
    outputs.dir(outputDir)
    doLast {
        val width = 320
        val height = 180
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.color = Color(8, 9, 11)
        g.fillRect(0, 0, width, height)
        g.color = Color(229, 9, 20)
        g.fillRect(0, 0, 8, height)
        g.color = Color(22, 24, 30)
        g.fillOval(160, -90, 260, 260)
        val markImage = ImageIO.read(mark)
        g.drawImage(markImage, 26, 42, 96, 96, null)

        fun centered(text: String, y: Int, size: Int, color: Color, bold: Boolean) {
            g.font = Font(Font.SANS_SERIF, if (bold) Font.BOLD else Font.PLAIN, size)
            g.color = color
            val w = g.fontMetrics.stringWidth(text)
            g.drawString(text, 140 + (170 - w) / 2, y)
        }
        centered("CLOUDTV", 94, 38, Color.WHITE, true)
        centered("LIVE SPORTS", 120, 14, Color(229, 9, 20), true)
        g.dispose()
        val file = outputDir.get().file("drawable-xhdpi/tv_banner.png").asFile
        file.parentFile.mkdirs()
        ImageIO.write(image, "png", file)
    }
}

android.sourceSets.getByName("main").res.srcDir(generatedResDir)
tasks.named("preBuild") { dependsOn(generateTvBanner) }
