plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.darkeio.studypulse"
    compileSdk = 34

    signingConfigs {
        getByName("debug") {
            storeFile = file("novapulse.keystore")
            storePassword = "novapulse123"
            keyAlias = "novapulse"
            keyPassword = "novapulse123"
        }
    }

    defaultConfig {
        applicationId = "com.darkeio.studypulse"
        minSdk = 26
        targetSdk = 34
        versionCode = 20
        versionName = "20.1"  
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.github.bumptech.glide:glide:4.16.0")

    // Firebase + Google Sign-In
    implementation(platform("com.google.firebase:firebase-bom:33.5.1"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-database")
    implementation("com.google.android.gms:play-services-auth:21.2.0")

    // OneSignal Push Notifications
    implementation("com.onesignal:OneSignal:5.1.25")

    // Telegram .tgs Animated Emojis & Reaction Bursts (Lottie)
    implementation("com.airbnb.android:lottie:6.4.0")
}
