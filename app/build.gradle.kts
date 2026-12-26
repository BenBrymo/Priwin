plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The one place the version is set: it feeds versionName and the APK file names.
val appVersion = "26.96"

android {
    namespace = "com.predictengines.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.predictengines.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 256
        versionName = appVersion

        // Priwin (pro) is the power-user app; the lite flavor is "Priwin Picks" for normal bettors.
        buildConfigField("boolean", "LITE", "false")
        buildConfigField("String", "PACK_URL", "\"\"")
        // Crash reports go to the developer's Telegram bot. The two values come from GitHub secrets (never from the code).
        buildConfigField("String", "CRASH_BOT_TOKEN", "\"${(System.getenv("CRASH_BOT_TOKEN") ?: "").filter { it.isLetterOrDigit() || it == ':' || it == '_' || it == '-' }}\"")
        buildConfigField("String", "CRASH_CHAT_ID", "\"${(System.getenv("CRASH_CHAT_ID") ?: "").filter { it.isLetterOrDigit() || it == '-' }}\"")

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    // One fixed signing key for every build (local or GitHub), so a new APK installs OVER the old one
    // and keeps its data. Without this, each GitHub run signs with a different temporary key.
    signingConfigs {
        create("priwin") {
            storeFile = file("priwin.keystore")
            storePassword = "priwin-keystore"
            keyAlias = "priwin"
            keyPassword = "priwin-keystore"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("priwin")
        }
        release {
            signingConfig = signingConfigs.getByName("priwin")
            isMinifyEnabled = true
            isShrinkResources = true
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

    buildFeatures {
        compose = true
        buildConfig = true
    }

    flavorDimensions += "edition"
    productFlavors {
        create("pro") {
            dimension = "edition"
        }
        create("lite") {
            dimension = "edition"
            applicationIdSuffix = ".lite"
            versionNameSuffix = "-picks"
            buildConfigField("boolean", "LITE", "true")
            // The https link of the data pack (the zip made by "Publish data pack" in Priwin). Put it between the quotes.
            // Hosts that send an ETag (GitHub Pages, raw.githubusercontent.com) let the app skip downloads when nothing changed.
            buildConfigField("String", "PACK_URL", "\"https://raw.githubusercontent.com/BenBrymo/priwin-picks-data/refs/heads/main/pack.zip\"")
        }
    }

    // APK files carry the version: Priwin-14.4-release.apk and PriwinPicks-14.4-release.apk
    applicationVariants.all {
        val flavor = productFlavors.first().name
        val base = if (flavor == "lite") "PriwinPicks" else "Priwin"
        outputs.all {
            (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName = "$base-$appVersion-${buildType.name}.apk"
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    // push notifications: Priwin Picks only
    "liteImplementation"("com.google.firebase:firebase-messaging:24.0.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.fragment:fragment-ktx:1.8.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    debugImplementation("androidx.compose.ui:ui-tooling")

    // unit tests only; nothing here goes into the app
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
