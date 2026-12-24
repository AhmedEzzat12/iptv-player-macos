// Playback for both Android apps: what to play, and the ExoPlayer controller with its watchdog, failover, resume, Up Next
// and skip segments. Screens (TV and phone) only draw it and send it commands. libmpv comes here later.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.tuner.player"
    compileSdk = TunerBuild.COMPILE_SDK
    defaultConfig { minSdk = TunerBuild.MIN_SDK }
    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(TunerBuild.JAVA_TARGET)
        targetCompatibility = JavaVersion.toVersion(TunerBuild.JAVA_TARGET)
    }
}

dependencies {
    api(project(":shared"))
    api(libs.media3.exoplayer)
    api(libs.media3.ui)
    implementation(libs.media3.hls)
    implementation(libs.media3.okhttp)
    implementation(libs.media3.session)
}
