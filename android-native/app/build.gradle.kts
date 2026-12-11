import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use(::load)
    }
}

fun readRawConfig(key: String): String {
    return (localProps.getProperty(key) ?: System.getenv(key) ?: "").trim()
}

fun readConfigSecret(key: String): String {
    return readRawConfig(key).replace("\\", "\\\\").replace("\"", "\\\"")
}

val defaultReleaseKeystore = file("${System.getProperty("user.home")}/.android/keystores/noir-release.jks")
val releaseStoreFilePath = readRawConfig("NOIR_RELEASE_STORE_FILE")
val releaseStorePassword = readRawConfig("NOIR_RELEASE_STORE_PASSWORD")
val releaseKeyAlias = readRawConfig("NOIR_RELEASE_KEY_ALIAS")
val releaseKeyPassword = readRawConfig("NOIR_RELEASE_KEY_PASSWORD")
val resolvedReleaseStoreFile = releaseStoreFilePath
    .takeIf { it.isNotEmpty() }
    ?.let { path ->
        val candidate = file(path)
        if (candidate.isAbsolute) candidate else rootProject.file(path)
    }
    ?: defaultReleaseKeystore.takeIf { it.exists() }
val hasReleaseSigning = resolvedReleaseStoreFile?.exists() == true &&
    releaseStorePassword.isNotEmpty() &&
    releaseKeyAlias.isNotEmpty() &&
    releaseKeyPassword.isNotEmpty()

val rawVersionCode = (
    providers.gradleProperty("NOIR_VERSION_CODE").orNull
        ?: providers.environmentVariable("NOIR_VERSION_CODE").orNull
    )?.trim().orEmpty()
val resolvedVersionCode = if (rawVersionCode.isNotEmpty()) {
    rawVersionCode.toIntOrNull()?.takeIf { it > 0 }
        ?: throw GradleException("Invalid NOIR_VERSION_CODE='$rawVersionCode'. Expected a positive integer.")
} else {
    3
}

val rawVersionName = (
    providers.gradleProperty("NOIR_VERSION_NAME").orNull
        ?: providers.environmentVariable("NOIR_VERSION_NAME").orNull
    )?.trim().orEmpty()
val resolvedVersionName = rawVersionName.ifEmpty { "1.0.0-alpha03" }

android {
    namespace = "com.tejasjain.noir"
    compileSdk = 37
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "com.tejasjain.noir"
        minSdk = 26
        targetSdk = 36
        versionCode = resolvedVersionCode
        versionName = resolvedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "SUPABASE_URL", "\"${readConfigSecret("SUPABASE_URL")}\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${readConfigSecret("SUPABASE_ANON_KEY")}\"")
        buildConfigField("String", "GITHUB_OWNER", "\"${readConfigSecret("GITHUB_OWNER").ifBlank { "Tejas-jain1" }}\"")
        buildConfigField("String", "GITHUB_REPO", "\"${readConfigSecret("GITHUB_REPO").ifBlank { "noir" }}\"")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = resolvedReleaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "META-INF/INDEX.LIST"
            excludes += "META-INF/DEPENDENCIES"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.ui)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)

    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.supabase.postgrest)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.guava)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
