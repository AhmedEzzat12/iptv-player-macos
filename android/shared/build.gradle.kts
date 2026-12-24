// What both Android apps (TV and phone) build on above :data: the app-wide services, settings and screen memory.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.tuner.shared"
    compileSdk = TunerBuild.COMPILE_SDK
    defaultConfig { minSdk = TunerBuild.MIN_SDK }
    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(TunerBuild.JAVA_TARGET)
        targetCompatibility = JavaVersion.toVersion(TunerBuild.JAVA_TARGET)
    }
}

dependencies {
    api(project(":data"))
    api(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.kotlinx.coroutines.core)
}
