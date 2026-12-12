plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.dynamicisland.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dynamicisland.android"
        // DisplayCutout API tersedia sejak API 28. Ketiga HP uji (Android 11/13/14) di atas ini.
        minSdk = 28
        // 34 agar perilaku Foreground Service Android 14 teruji sejak spike.
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0-spike"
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

// Nama APK publik: flota-<versi>-<buildType>.apk  (mis. flota-0.1.0-spike-debug.apk)
// AGP 8.13: API VariantOutput baru tidak lagi mengekspos outputFileName,
// jadi dipakai jalur legacy applicationVariants (masih tersedia di seri 8.x).
@Suppress("DEPRECATION")
android.applicationVariants.configureEach outer@{
    outputs.configureEach {
        if (this is com.android.build.gradle.api.ApkVariantOutput) {
            outputFileName = "flota-${this@outer.versionName}-${this@outer.buildType.name}.apk"
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
