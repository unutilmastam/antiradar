plugins {
    alias(libs.plugins.ogoh.android.application)
    alias(libs.plugins.ogoh.android.compose)
    alias(libs.plugins.ogoh.android.hilt)
}

// Release signing comes from CI secrets (docs/SETUP.md). Without them CI builds a debug APK.
val keystorePath: String? = System.getenv("OGOH_KEYSTORE_PATH")
val hasReleaseSigning = keystorePath != null && file(keystorePath).exists()

android {
    namespace = "uz.itcode.ogoh"

    defaultConfig {
        applicationId = "uz.itcode.ogoh"
        // GitHub run number keeps versionCode increasing between CI builds (self-update, Phase 11).
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "1.0." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
        // Server address (docs/01 §3). Override for a test server: -Pogoh.apiBaseUrl=https://.../
        val apiBaseUrl = (findProperty("ogoh.apiBaseUrl") as String?) ?: "https://ogoh.itcode.uz/"
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(requireNotNull(keystorePath))
                storePassword = System.getenv("OGOH_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("OGOH_KEY_ALIAS")
                keyPassword = System.getenv("OGOH_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    buildFeatures {
        buildConfig = true
    }

    // Debug "Simulyatsiya" plays the scenario routes (docs/11-quality.md §2) from assets.
    sourceSets.getByName("debug").assets.srcDir("../../tools/routes")

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:database"))
    implementation(project(":core:network"))
    implementation(project(":core:datastore"))
    implementation(project(":core:location"))
    implementation(project(":core:audio"))
    implementation(project(":engine:alert"))
    implementation(project(":engine:brake"))
    implementation(project(":data:cameras"))
    implementation(project(":data:reports"))
    implementation(project(":hw:laser"))
    implementation(project(":service:drive"))
    implementation(project(":feature:drive"))
    implementation(project(":feature:map"))
    implementation(project(":feature:report"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:module"))
    implementation(project(":feature:onboarding"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.timber)
    implementation(libs.acra.http)
    implementation(libs.okhttp)
}
