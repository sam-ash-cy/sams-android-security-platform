import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "sams.security.app"
    compileSdk = 36
    defaultConfig {
        applicationId = providers.gradleProperty("app.id").get()
        val linkScheme = providers.gradleProperty("app.linkScheme").get()
        manifestPlaceholders["linkScheme"] = linkScheme
        buildConfigField("String", "LINK_SCHEME", "\"$linkScheme\"")
        minSdk = 30
        targetSdk = 36
        // Release CI passes -PappVersion=<tag without v>; versionCode is derived so it always rises with SemVer.
        versionName = appVersion
        versionCode = appVersionCode
    }

    // One product flavor per catalogue/brands/<id>.json (ADR 0008). Adding a brand needs no code change.
    flavorDimensions += "brand"
    productFlavors {
        brands.forEach { b ->
            create(b.id) {
                dimension = "brand"
                if (b.suffix.isNotEmpty()) applicationIdSuffix = b.suffix
                resValue("string", "app_name", b.appName)
                resValue("string", "app_launcher_name", b.launcherName)
                buildConfigField("String", "BRAND_ID", "\"${b.id}\"")
            }
        }
    }

    // Release signing comes only from the environment (CI secrets, ADR 0013); nothing is committed.
    // Without it, release builds are unsigned, so `./gradlew build` still works locally.
    val signing = System.getenv("SIGNING_STORE_FILE")?.takeIf { it.isNotBlank() }?.let { store ->
        signingConfigs.create("release") {
            storeFile = file(store)
            storePassword = System.getenv("SIGNING_STORE_PASSWORD")
            keyAlias = System.getenv("SIGNING_KEY_ALIAS")
            keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            enableV2Signing = true
            enableV3Signing = true
        }
    }
    buildTypes {
        release {
            signingConfig = signing
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    // The catalogue ships inside the signed APK (ADR 0010); never loaded from external storage.
    sourceSets["main"].assets.srcDir(rootProject.file("catalogue"))
    lint { abortOnError = true }
}

kotlin { jvmToolchain(17) }

/** Brand files parsed at configuration time; ids become flavor names, so they are checked strictly. */
data class BrandFlavor(val id: String, val appName: String, val suffix: String, val launcherName: String)

val brands: List<BrandFlavor>
    get() = rootProject.file("catalogue/brands").listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }.map { f ->
        @Suppress("UNCHECKED_CAST")
        val json = JsonSlurper().parse(f) as Map<String, Any?>
        val id = requireNotNull(json["id"] as? String) { "${f.name}: missing string \"id\"" }
        val name = requireNotNull(json["appName"] as? String) { "${f.name}: missing string \"appName\"" }
        val suffix = (json["applicationIdSuffix"] as? String).orEmpty()
        require(id == f.nameWithoutExtension) { "${f.name}: id must match the file name" }
        require(Regex("^[a-z][a-z0-9]{1,30}$").matches(id)) { "${f.name}: id must be lowercase letters and digits" }
        require(suffix.isEmpty() || Regex("""^(\.[a-z][a-z0-9_]*)+$""").matches(suffix)) { "${f.name}: bad applicationIdSuffix" }
        require(name.isNotBlank() && name.length <= 30 && name.none { it in """<>&'"\@?""" }) { "${f.name}: bad appName" }
        val launcher = (json["launcherName"] as? String) ?: name
        require(launcher.isNotBlank() && launcher.length <= 30 && launcher.none { it in """<>&'"\@?""" }) { "${f.name}: bad launcherName" }
        BrandFlavor(id, name, suffix, launcher)
    }.also { list -> require(list.map { it.suffix }.toSet().size == list.size) { "two brands share an applicationIdSuffix" } }

/** Release CI passes -PappVersion; other builds take the latest release tag (vX.Y.Z), else 1.0.0. */
val appVersion: String
    get() = (findProperty("appVersion") as String?) ?: runCatching {
        providers.exec {
            commandLine("git", "describe", "--tags", "--abbrev=0", "--match", "v[0-9]*")
            isIgnoreExitValue = true
        }.standardOutput.asText.get().trim().removePrefix("v")
    }.getOrNull()?.takeIf { it.isNotEmpty() } ?: "1.0.0"

/**
 * major*10^7 + minor*10^5 + patch*100 + stage. A pre-release takes the trailing number of its suffix
 * (rc1 -> 1, none -> 1, capped at 98) and the final release 99, so v1.0.0 always updates over v1.0.0-rc2.
 */
val appVersionCode: Int
    get() {
        val m = Regex("""^(\d{1,2})\.(\d{1,2})\.(\d{1,3})(?:-([0-9A-Za-z.]+))?$""").matchEntire(appVersion)
            ?: error("appVersion must be SemVer (major and minor up to 99, patch up to 999), got $appVersion")
        val (major, minor, patch, pre) = m.destructured
        val stage = if (pre.isEmpty()) 99 else (Regex("""(\d+)$""").find(pre)?.value?.toInt() ?: 1).coerceIn(1, 98) // never 0: Android rejects versionCode 0 (0.0.0-dev)
        return major.toInt() * 10_000_000 + minor.toInt() * 100_000 + patch.toInt() * 100 + stage
    }

dependencies {
    implementation(project(":shared:catalogue"))
    implementation(project(":shared:store"))
    implementation(project(":android:privilege"))
    implementation(project(":android:executors"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    // App lock (ADR 0018): BiometricPrompt needs a FragmentActivity.
    implementation(libs.androidx.biometric)
    // Opt-in background check (ADR 0018); its merged manifest entries are listed there.
    implementation(libs.androidx.work.runtime)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.lifecycle.viewmodel.navigation3)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}
