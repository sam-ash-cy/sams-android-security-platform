plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "sams.security.privilege"
    compileSdk = 36
    defaultConfig { minSdk = 30 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":shared:core"))
    api(libs.kotlinx.coroutines.core)
    // Shizuku-API (MIT), approved in ADR 0003 for this module only.
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
}
