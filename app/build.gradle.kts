plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
    id("com.google.android.libraries.mapsplatform.secrets-gradle-plugin")
}

secrets {
    propertiesFileName = ".env"
    defaultPropertiesFileName = ".env.example"
}

android {
    namespace = "nl.misterverhoef.lekkerweertje"
    compileSdk = 36

    defaultConfig {
        val baseVersionCode = 4
        val ciBuildNumber = providers.gradleProperty("appBuildNumber").orNull?.toIntOrNull() ?: 0
        val effectiveVersionCode = providers.gradleProperty("appVersionCode").orNull?.toIntOrNull()
            ?: if (ciBuildNumber > 0) baseVersionCode * 1000 + ciBuildNumber else baseVersionCode

        applicationId = "nl.misterverhoef.lekkerweertje"
        minSdk = 26
        targetSdk = 36
        versionCode = effectiveVersionCode
        versionName = "0.4.0"
        buildConfigField("int", "APP_BUILD_NUMBER", "$ciBuildNumber")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.11.00"))
    implementation("androidx.activity:activity-compose:1.12.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material3:material3-window-size-class")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")

    // Coroutines & Serialization
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")

    // Networking & Image / Map Tile Caching
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Room Offline Cache (KSP)
    implementation("androidx.room:room-runtime:2.7.1")
    implementation("androidx.room:room-ktx:2.7.1")
    ksp("androidx.room:room-compiler:2.7.1")

    // DataStore Preferences
    implementation("androidx.datastore:datastore-preferences:1.1.4")

    // WorkManager for opt-in periodic background weather alert checks & widget sync
    implementation("androidx.work:work-runtime-ktx:2.10.1")

    // Jetpack Glance for OLED Liquid Crystal Android Home Screen Widgets
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.glance:glance-material3:1.1.1")

    // Play-compliant Hybrid In-App Updates (Google Play Core Flexible Updates + In-App Custom Tabs)
    implementation("com.google.android.play:app-update-ktx:2.1.0")
    implementation("androidx.browser:browser:1.10.0")

    // Unit Testing
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
