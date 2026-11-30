plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.qiblio.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.qiblio.app"
        // Android 8.0+ (covers the vast majority of active devices; enables java.time and adaptive icons)
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "2.2.0"

        // Server and map endpoints come from gradle.properties / -P flags, never from source code.
        // qiblio.serverUrl: address of your Qıblio panel/API (empty = app works fully offline without account features).
        val serverUrl = (project.findProperty("qiblio.serverUrl") as String?)?.trim().orEmpty()
        buildConfigField("String", "QIBLIO_SERVER_URL", "\"${serverUrl.trimEnd('/')}\"")
        // qiblio.mapTileUrl: raster tile server for the mosque map (OpenStreetMap by default; see docs/API_VE_SERVISLER.txt).
        val tileUrl = (project.findProperty("qiblio.mapTileUrl") as String?)?.trim()?.ifEmpty { null }
            ?: "https://tile.openstreetmap.org/"
        buildConfigField("String", "MAP_TILE_URL", "\"$tileUrl\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        // Fixed debug key kept in the project (app/signing/debug.keystore): every debug build – on any
        // computer or in GitHub Actions – gets the same signature, so a newer APK installs over the
        // previous one without uninstalling. It is only for testing; never use it for Google Play.
        getByName("debug") {
            storeFile = file("signing/debug.keystore")
            storeType = "pkcs12"
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Signed with the debug key so a release build can be installed for testing.
            // Before publishing on Google Play create your own key (see README.md).
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests {
            isReturnDefaultValues = true
        }
    }

    // Name the APK files "Qiblio.apk" (debug) and "Qiblio-release.apk" (release).
    applicationVariants.all {
        val variantName = name
        outputs.all {
            val output = this as com.android.build.gradle.internal.api.BaseVariantOutputImpl
            output.outputFileName = if (variantName == "debug") "Qiblio.apk" else "Qiblio-$variantName.apk"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.guava)

    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.datasource)
    implementation(libs.androidx.media3.database)

    // Mosque map (OpenStreetMap tiles) and Google Play subscriptions.
    implementation(libs.osmdroid.android)
    implementation(libs.play.billing)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.espresso)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
