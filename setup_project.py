import os

REPO_NAME = "capibaram-widget"  # GitHub repo adın farklıysa burayı düzelt

files = {
    ".github/workflows/build.yml": r'''name: Build & Release Signed APK

on:
  push:
    branches: [ main, master ]
  workflow_dispatch:

permissions:
  contents: write

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout code
        uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: 'temurin'
          java-version: '17'

      - name: Generate Fixed Signing Keystore
        run: |
          if [ ! -f app/release.keystore ]; then
            keytool -genkeypair -v -keystore app/release.keystore -alias capibara -keyalg RSA -keysize 2048 -validity 10000 -storepass capibara123 -keypass capibara123 -dname "CN=Capibaram, OU=App, O=Capibaram, L=Istanbul, S=Istanbul, C=TR"
            git config user.name "github-actions[bot]"
            git config user.email "github-actions[bot]@users.noreply.github.com"
            git add app/release.keystore
            git commit -m "chore: save fixed release keystore"
            git push
          fi

      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.7'

      - name: Build Signed Release APK
        run: |
          VER_CODE=$((10 + GITHUB_RUN_NUMBER))
          echo "VER_CODE=$VER_CODE" >> $GITHUB_ENV
          gradle assembleRelease -PverCode=$VER_CODE
          cp app/build/outputs/apk/release/app-release.apk Capibaram.apk

      - name: Publish to GitHub Release
        uses: softprops/action-gh-release@v2
        with:
          tag_name: latest
          name: Capibaram Son Sürüm
          body: "VERSION_CODE=${{ env.VER_CODE }}"
          files: Capibaram.apk
''',

    "app/build.gradle.kts": r'''plugins {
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
''',

    "app/src/main/res/xml/file_paths.xml": r'''<?xml version="1.0" encoding="utf-8"?>
<paths>
    <external-cache-path name="apk_updates" path="." />
</paths>
''',

    "app/src/main/AndroidManifest.xml": r'''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_DATA_SYNC" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
    <uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />

    <application
        android:allowBackup="true"
        android:icon="@drawable/ic_capy"
        android:label="Capibaram"
        android:supportsRtl="true"
        android:theme="@style/Theme.AppCompat.NoActionBar">

        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:launchMode="singleTop">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <receiver
            android:name=".CapibaraWidgetProvider"
            android:exported="true"
            android:label="Capibaram Widget">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
            </intent-filter>
            <meta-data
                android:name="android.appwidget.provider"
                android:resource="@xml/widget_info" />
        </receiver>

        <service
            android:name=".SyncService"
            android:enabled="true"
            android:exported="false"
            android:foregroundServiceType="dataSync" />

        <provider
            android:name="androidx.core.content.FileProvider"
            android:authorities="${applicationId}.fileprovider"
            android:exported="false"
            android:grantUriPermissions="true">
            <meta-data
                android:name="android.support.FILE_PROVIDER_PATHS"
                android:resource="@xml/file_paths" />
        </provider>

    </application>
</manifest>
'''
}

for path, content in files.items():
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        f.write(content)

main_kt = "app/src/main/java/com/capibaram/widget/MainActivity.kt"
with open(main_kt, "r", encoding="utf-8") as f:
    code = f.read()
code = code.replace('private val repoName = "capibaram-widget"', f'private val repoName = "{REPO_NAME}"')
with open(main_kt, "w", encoding="utf-8") as f:
    f.write(code)

print("✅ Release workflow ve OTA ayarları güncellendi!")