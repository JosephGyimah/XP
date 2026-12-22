plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Firebase sync is switched on only when app/google-services.json exists (this repo includes one).
// Delete it and the app builds and runs fully offline.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Signing key: the same key on every build, so updates install over the old app and Google sign-in
// matches the SHA-1 in Firebase. By default this is xp-debug.p12 in this folder (a shared, personal-use key).
// To use a private key instead, set the ANDROID_KEYSTORE_BASE64 and ANDROID_KEYSTORE_PASSWORD secrets (see README).
val xpKeystore: String? = System.getenv("XP_KEYSTORE")
val useRepoKey = xpKeystore == null

android {
    namespace = "com.jk.expensetracker"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.jk.expensetracker"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        val keyFile = if (useRepoKey) file("xp-debug.p12") else file(xpKeystore!!)
        if (keyFile.exists()) {
            create("xp") {
                storeFile = keyFile
                storePassword = if (useRepoKey) "xpdebug" else System.getenv("XP_KEYSTORE_PASSWORD")
                keyAlias = if (useRepoKey) "xp" else (System.getenv("XP_KEY_ALIAS") ?: "xp")
                keyPassword = if (useRepoKey) "xpdebug"
                    else (System.getenv("XP_KEY_PASSWORD") ?: System.getenv("XP_KEYSTORE_PASSWORD"))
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
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}
