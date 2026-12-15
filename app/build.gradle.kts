plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("app.cash.paparazzi")
}
/** Path to the release keystore, set only in the release workflow. */
val releaseKey: String? = System.getenv("DARKBOX_KEYSTORE")?.takeIf { it.isNotBlank() && file(it).exists() }

android {
    namespace = "com.basicphone.launcher"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.basicphone.launcher"
        minSdk = 28
        targetSdk = 35
        versionCode = 8
        versionName = "0.6.0"
    }
    signingConfigs {
        if (releaseKey != null) create("release") {
            storeFile = file(releaseKey)
            storePassword = System.getenv("DARKBOX_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("DARKBOX_KEY_ALIAS") ?: "darkbox"
            keyPassword = System.getenv("DARKBOX_KEY_PASSWORD") ?: System.getenv("DARKBOX_KEYSTORE_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            // Official releases are signed in CI with the key from repository secrets; everything else uses the debug key.
            signingConfig = if (releaseKey != null) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

dependencies {
    // UI components, all from wasabeef/awesome-android-ui (Material Components is the base they build on)
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")              // picker list: only visible rows are built          // buttons, cards, toggles, slider, sheets, dialogs
    implementation("com.facebook.shimmer:shimmer:0.5.0")                   // Shimmer for Android
    implementation("com.daimajia.androidanimations:library:2.4@aar")       // AndroidViewAnimations (entry, shake)
    implementation("com.daimajia.easing:library:2.4@aar")
    implementation("com.github.skydoves:powermenu:2.2.4")                  // PowerMenu (settings menu)
    implementation("com.github.skydoves:elasticviews:2.1.0")               // Elastic Views (press feedback)
    implementation("nl.dionsegijn:konfetti-xml:2.0.4")                     // Konfetti (session done)
    implementation("com.skyfishjy.ripplebackground:library:1.0.1@aar")     // Android Ripple Background (live pulse)
    implementation("dev.rikka.shizuku:api:13.1.5")                         // Shizuku: device-owner setup without a computer
    implementation("dev.rikka.shizuku:provider:13.1.5")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1") {  // real Android framework on the JVM
        exclude(group = "org.robolectric", module = "nativeruntime-dist-compat")  // 158 MB; only for native SQLite/graphics
    }
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
}
