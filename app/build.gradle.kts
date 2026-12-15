import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val propertiKeystore = Properties().apply {
    val berkas = rootProject.file("keystore.properties")
    if (berkas.exists()) {
        berkas.inputStream().use { load(it) }
    }
}

fun bacaKonfigSigning(kunciProperti: String, kunciEnv: String): String? =
    propertiKeystore.getProperty(kunciProperti)?.takeIf { it.isNotBlank() }
        ?: System.getenv(kunciEnv)?.takeIf { it.isNotBlank() }

val pathKeystore = bacaKonfigSigning("storeFile", "MUSEVAULT_KEYSTORE_PATH")
val sandiKeystore = bacaKonfigSigning("storePassword", "MUSEVAULT_KEYSTORE_PASSWORD")
val aliasKeystore = bacaKonfigSigning("keyAlias", "MUSEVAULT_KEY_ALIAS")
val sandiKey = bacaKonfigSigning("keyPassword", "MUSEVAULT_KEY_PASSWORD")
val signingTersedia = pathKeystore != null && sandiKeystore != null && aliasKeystore != null && sandiKey != null

android {
    namespace = "id.skydash.musevault"
    compileSdk = 35

    defaultConfig {
        applicationId = "id.skydash.musevault"
        minSdk = 28
        targetSdk = 35
        versionCode = 11
        versionName = "0.6.0"

        val pemilikGithub = (project.findProperty("MUSEVAULT_GITHUB_OWNER") as? String) ?: "skydashnet"
        val namaRepoGithub = (project.findProperty("MUSEVAULT_GITHUB_REPO") as? String) ?: "museng"
        buildConfigField("String", "GITHUB_PEMILIK", "\"$pemilikGithub\"")
        buildConfigField("String", "GITHUB_REPO", "\"$namaRepoGithub\"")
    }

    signingConfigs {
        if (signingTersedia) {
            create("release") {
                storeFile = file(pathKeystore!!)
                storePassword = sandiKeystore
                keyAlias = aliasKeystore
                keyPassword = sandiKey
            }
        }
    }

    buildTypes {
        debug {
            if (signingTersedia) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        release {
            if (signingTersedia) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":domain"))
    implementation(project(":data"))
    implementation(project(":designsystem"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.webkit)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
