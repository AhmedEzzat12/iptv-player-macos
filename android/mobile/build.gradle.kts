// The Android phone app, shown to users as "Antenna" (same Play listing and package as the TV app in :app).
// Design: ../docs/superpowers/specs/2026-12-24-android-phone-design.md; requirements: ../docs/antenna-ios-requirements.md

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/** Build number = commit count (as on TV and the Apple apps) plus the phone's offset; 1 outside a git checkout. */
val commitCount: Int = providers.exec {
    commandLine("git", "rev-list", "--count", "HEAD")
    isIgnoreExitValue = true
}.standardOutput.asText.map { it.trim().toIntOrNull() ?: 1 }.getOrElse(1)

android {
    namespace = "app.tuner.mobile"
    compileSdk = TunerBuild.COMPILE_SDK

    defaultConfig {
        applicationId = TunerBuild.APPLICATION_ID
        minSdk = TunerBuild.MIN_SDK
        targetSdk = TunerBuild.TARGET_SDK
        versionCode = TunerBuild.PHONE_VERSION_OFFSET + commitCount
        versionName = rootProject.file("VERSION").readText().trim()
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // For the owner's phone: installs next to any copy they use (app.antenna.player.scratch), never over it.
        create("scratch") {
            initWith(getByName("release"))
            applicationIdSuffix = ".scratch"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(TunerBuild.JAVA_TARGET)
        targetCompatibility = JavaVersion.toVersion(TunerBuild.JAVA_TARGET)
    }

    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":data"))
    implementation(project(":shared"))
    implementation(project(":player"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.coil.compose)
    implementation(libs.coil.okhttp)
    implementation(libs.androidx.profileinstaller)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(kotlin("test-junit5"))
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }
