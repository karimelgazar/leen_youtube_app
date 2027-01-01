plugins {
    id("com.android.application")
}

android {
    namespace = "app.leen"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.leen"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1-playback-test"
    }

    // GeckoView is large, so build one APK per CPU type:
    // arm64-v8a for the tablet, x86_64 for the emulator.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "x86_64")
            isUniversalApk = false
        }
    }
}

dependencies {
    implementation("org.mozilla.geckoview:geckoview:162.0.20261218144139")
}
