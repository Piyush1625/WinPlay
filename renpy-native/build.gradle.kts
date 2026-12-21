plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "org.renpy.android"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
            keepDebugSymbols += "**/*.so"
        }
    }

    lint {
        abortOnError = false
    }
}

dependencies {
    implementation("com.google.android.play:asset-delivery:2.3.0")
    implementation("com.google.android.play:age-signals:0.0.3")
    implementation("androidx.activity:activity:1.9.3")
    implementation("androidx.core:core:1.15.0")
    implementation("org.slf4j:slf4j-api:2.0.17")
    implementation(libs.slf4j.android)
}
