plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.jadwal_sholat"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.jadwal_sholat"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    // Lokasi GPS akurat dari Google Play Services
    implementation("com.google.android.gms:play-services-location:21.3.0")

    // Perhitungan jadwal sholat offline & sudut arah kiblat
    implementation("com.batoulapps.adhan:adhan:1.2.1")
}