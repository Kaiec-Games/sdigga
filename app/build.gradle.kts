plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.android.gms.oss-licenses-plugin")
}

android {
    namespace = "com.kaiec.stickerapp"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.kaiec.stickerapp"
        minSdk = 29
        targetSdk = 36
        versionCode = 3
        versionName = "0.2.1"
        // -PsideBySide: test build that can be installed next to the Play version
        if (project.hasProperty("sideBySide")) applicationIdSuffix = ".test"
    }

    // Upload key credentials live outside the repo in ~/.gradle/gradle.properties:
    //   STICKER_UPLOAD_STORE_FILE, STICKER_UPLOAD_STORE_PASSWORD,
    //   STICKER_UPLOAD_KEY_ALIAS, STICKER_UPLOAD_KEY_PASSWORD
    val uploadStoreFile = providers.gradleProperty("STICKER_UPLOAD_STORE_FILE").orNull
    val hasUploadKey = uploadStoreFile != null && file(uploadStoreFile).exists()
    signingConfigs {
        if (hasUploadKey) {
            create("release") {
                storeFile = file(uploadStoreFile!!)
                storePassword = providers.gradleProperty("STICKER_UPLOAD_STORE_PASSWORD").get()
                keyAlias = providers.gradleProperty("STICKER_UPLOAD_KEY_ALIAS").get()
                keyPassword = providers.gradleProperty("STICKER_UPLOAD_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Signed with the Play upload key if its credentials are configured
            // (~/.gradle/gradle.properties), otherwise with the debug key for sideloading.
            signingConfig = if (hasUploadKey) signingConfigs.getByName("release")
                            else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.ui:ui-tooling-preview")

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.navigation:navigation-compose:2.9.0")
    implementation("io.coil-kt:coil-compose:2.7.0")

    // On-device subject cutout
    implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")
}
