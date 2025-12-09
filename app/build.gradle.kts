plugins {
    id("com.android.application")
    id("com.google.gms.google-services")
}

android {
    namespace = "com.infowave.highwayhelppartner"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.infowave.highwayhelppartner"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}

// FORCE COMPATIBLE VERSIONS
// This block prevents Gradle from auto-upgrading to incompatible alpha versions
configurations.all {
    resolutionStrategy {
        force("androidx.activity:activity:1.9.0")
    }
}

dependencies {
    // Core Android - Using stable versions compatible with SDK 34
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")

    // CRITICAL FIX: Force activity version to 1.9.0 to fix the AAR metadata error
    implementation("androidx.activity:activity:1.9.0")

    // Retrofit (Server Connection)
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")

    // Google Maps & Location
    implementation("com.google.android.gms:play-services-maps:18.2.0")
    implementation("com.google.android.gms:play-services-location:21.1.0")

    // Glide (Image Loading)
    implementation("com.github.bumptech.glide:glide:4.16.0")

    // Testing
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")

    implementation(platform("com.google.firebase:firebase-bom:34.6.0"))
    implementation("com.google.firebase:firebase-analytics")
    implementation ("com.google.firebase:firebase-messaging:23.4.0")
}