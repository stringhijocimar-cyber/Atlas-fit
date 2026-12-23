import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "br.com.atlasfit"
    compileSdk = 35

    defaultConfig {
        // 5.0.6 isolated candidate: preserve both 4.x and 5.0.5 installations.
        applicationId = "br.com.atlasfit.motionpreview506"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "5.0.6"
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


