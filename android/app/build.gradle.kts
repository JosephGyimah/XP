plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Firebase sync is switched on only when app/google-services.json exists
// (the GitHub build writes it from the GOOGLE_SERVICES_JSON secret). Without it the app builds and runs offline.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Stable signing key, so updates install over the old app and Google sign-in matches the SHA-1 in Firebase.
// The GitHub build sets XP_KEYSTORE from the ANDROID_KEYSTORE_BASE64 secret. Without it the normal debug key is used.
val xpKeystore: String? = System.getenv("XP_KEYSTORE")

android {
    namespace = "com.jk.expensetracker"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.jk.expensetracker"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    signingConfigs {
        if (xpKeystore != null && file(xpKeystore).exists()) {
            create("xp") {
                storeFile = file(xpKeystore)
                storePassword = System.getenv("XP_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("XP_KEY_ALIAS") ?: "xp"
                keyPassword = System.getenv("XP_KEY_PASSWORD") ?: System.getenv("XP_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            signingConfigs.findByName("xp")?.let { signingConfig = it }
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
    implementation(libs.kotlinx.coroutines.play.services)

    testImplementation(libs.junit)
}
