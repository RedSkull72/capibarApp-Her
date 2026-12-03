plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

val dynamicVerCode = (project.findProperty("verCode") as String?)?.toIntOrNull() ?: 10

android {
    namespace = "com.capibaram.widget"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.capibaram.widget"
        minSdk = 24
        targetSdk = 34
        versionCode = dynamicVerCode
        versionName = "1.$dynamicVerCode"
    }

    signingConfigs {
        create("release") {
            storeFile = file("release.keystore")
            storePassword = "capibara123"
            keyAlias = "capibara"
            keyPassword = "capibara123"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation(platform("com.google.firebase:firebase-bom:33.5.1"))
    implementation("com.google.firebase:firebase-database-ktx")
}