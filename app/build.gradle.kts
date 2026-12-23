import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "br.com.atlasfit"
    compileSdk = 35

    defaultConfig {
        // 5.0.7 isolated candidate: preserve 4.x and older preview installations.
        applicationId = "br.com.atlasfit.motionpreview507"
        minSdk = 26
        targetSdk = 35
        versionCode = 8
        versionName = "5.0.7"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}


