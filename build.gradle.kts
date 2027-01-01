buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // The Android plugin bundles an older Kotlin than GeckoView is built with.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}

plugins {
    id("com.android.application") version "9.5.3" apply false
}
