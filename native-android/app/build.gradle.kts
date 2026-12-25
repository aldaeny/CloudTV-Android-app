import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

fun propOrEnv(name: String, env: String, default: String): String {
    val value = providers.gradleProperty(name).orNull
        ?: providers.environmentVariable(env).orNull
        ?: default
    return value.replace("\\", "\\\\").replace("\"", "\\\"")
}

// Optional services (Provider Code, Relay, football data, backup host) default to empty so the
// UI keeps their sections hidden until the user configures them in Settings.
val plusProductId = propOrEnv("cloudtv.plus.productId", "CLOUDTV_PLUS_PRODUCT_ID", "cloudtv_plus_annual")
val backupProviderUrl = propOrEnv("cloudtv.backup.url", "CLOUDTV_BACKUP_URL", "")
val providerCodeUrl = propOrEnv("cloudtv.providerCode.url", "CLOUDTV_PROVIDER_CODE_URL", "")
val relayBaseUrl = propOrEnv("cloudtv.relay.url", "CLOUDTV_RELAY_URL", "")
val footballApiUrl = propOrEnv("cloudtv.football.url", "CLOUDTV_FOOTBALL_URL", "")
// Google Cast Default Media Receiver; overridable for a custom receiver.
val castReceiverAppId = propOrEnv("cloudtv.cast.receiverAppId", "CLOUDTV_CAST_RECEIVER_APP_ID", "CC1AD845")

android {
    namespace = "co.cloudtv.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "co.cloudtv.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 30
        versionName = "3.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true

        buildConfigField("String", "PLUS_PRODUCT_ID", "\"$plusProductId\"")
        buildConfigField("String", "DEFAULT_BACKUP_URL", "\"$backupProviderUrl\"")
        buildConfigField("String", "DEFAULT_PROVIDER_CODE_URL", "\"$providerCodeUrl\"")
        buildConfigField("String", "DEFAULT_RELAY_URL", "\"$relayBaseUrl\"")
        buildConfigField("String", "DEFAULT_FOOTBALL_URL", "\"$footballApiUrl\"")
        buildConfigField("String", "CAST_RECEIVER_APP_ID", "\"$castReceiverAppId\"")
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
    implementation(libs.androidx.lifecycle.process)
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
    implementation(libs.androidx.media3.exoplayer.dash)
    implementation(libs.androidx.media3.ui)

    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.billing.ktx)
    implementation(libs.play.services.cast.framework)
    implementation(libs.androidx.mediarouter)
    implementation(libs.androidx.appcompat)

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
    androidTestImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// Generates the launcher icon (a dark house/screen with a warm orange play triangle) and the
// Android TV banner at build time, so the repository carries no hand-made binary assets and
// every build produces identical branding.
val generatedResDir = layout.buildDirectory.dir("generated/cloudtvRes")
val generateBranding by tasks.registering {
    val outputDir = generatedResDir
    outputs.dir(outputDir)

    fun paintIcon(size: Int, withBackground: Boolean): BufferedImage {
        val image = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g: Graphics2D = image.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        val s = size.toFloat() / 108f
        if (withBackground) {
            val pad = if (size >= 432) 0f else size * 0.06f
            g.color = Color(11, 13, 18)
            g.fill(RoundRectangle2D.Float(pad, pad, size - pad * 2, size - pad * 2, size * 0.24f, size * 0.24f))
            g.color = Color(24, 28, 38)
            g.fillOval((size * 0.42f).toInt(), (-size * 0.28f).toInt(), (size * 0.95f).toInt(), (size * 0.95f).toInt())
        }
        g.color = Color(245, 247, 250)
        g.stroke = BasicStroke(4.4f * s, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        val roof = Path2D.Float()
        roof.moveTo(20.0 * s, 52.0 * s)
        roof.lineTo(54.0 * s, 24.0 * s)
        roof.lineTo(88.0 * s, 52.0 * s)
        g.draw(roof)
        val walls = Path2D.Float()
        walls.moveTo(30.0 * s, 48.0 * s)
        walls.lineTo(30.0 * s, 84.0 * s)
        walls.lineTo(78.0 * s, 84.0 * s)
        walls.lineTo(78.0 * s, 48.0 * s)
        g.draw(walls)
        g.color = Color(245, 138, 46)
        val play = Path2D.Float()
        play.moveTo(45.0 * s, 48.0 * s)
        play.lineTo(46.0 * s, 73.0 * s)
        play.lineTo(67.0 * s, 60.5 * s)
        play.closePath()
        g.fill(play)
        g.dispose()
        return image
    }

    doLast {
        val densities = mapOf("mdpi" to 48, "hdpi" to 72, "xhdpi" to 96, "xxhdpi" to 144, "xxxhdpi" to 192)
        for ((density, px) in densities) {
            val file = outputDir.get().file("mipmap-$density/ic_launcher.png").asFile
            file.parentFile.mkdirs()
            ImageIO.write(paintIcon(px, true), "png", file)
        }
        val foreground = outputDir.get().file("drawable-xxxhdpi/ic_launcher_foreground.png").asFile
        foreground.parentFile.mkdirs()
        ImageIO.write(paintIcon(432, false), "png", foreground)

        val banner = BufferedImage(320, 180, BufferedImage.TYPE_INT_ARGB)
        val bg = banner.createGraphics()
        bg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        bg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        bg.color = Color(11, 13, 18)
        bg.fillRect(0, 0, 320, 180)
        bg.color = Color(24, 28, 38)
        bg.fillOval(190, -70, 240, 240)
        bg.color = Color(245, 138, 46)
        bg.fillRect(0, 0, 7, 180)
        bg.drawImage(paintIcon(96, false), 30, 42, 96, 96, null)
        bg.font = Font(Font.SANS_SERIF, Font.BOLD, 34)
        bg.color = Color(245, 247, 250)
        bg.drawString("CLOUDTV", 150, 98)
        bg.font = Font(Font.SANS_SERIF, Font.PLAIN, 13)
        bg.color = Color(245, 138, 46)
        bg.drawString("IPTV PLAYER", 152, 120)
        bg.dispose()
        val bannerFile = outputDir.get().file("drawable-xhdpi/tv_banner.png").asFile
        bannerFile.parentFile.mkdirs()
        ImageIO.write(banner, "png", bannerFile)
    }
}

android.sourceSets.getByName("main").res.srcDir(generatedResDir)
tasks.named("preBuild") { dependsOn(generateBranding) }
