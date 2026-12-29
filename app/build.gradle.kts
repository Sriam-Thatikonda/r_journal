import java.util.Properties
import java.io.FileInputStream
import java.io.FileOutputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    kotlin("kapt")
}

// Auto-increment Versioning Logic
val versionPropsFile = file("version.properties")
val versionProps = Properties()
if (versionPropsFile.exists()) {
    versionProps.load(FileInputStream(versionPropsFile))
}

var code = (versionProps["VERSION_CODE"] as String? ?: "1").toInt()
var buildNum = (versionProps["BUILD_NUMBER"] as String? ?: "0").toInt()
val versionPrefix = versionProps["VERSION_NAME_PREFIX"] as String? ?: "1.1"

// Only increment on actual builds (assemble/install), not sync
if (gradle.startParameter.taskNames.any { it.contains("assemble") || it.contains("install") }) {
    code++
    buildNum++
    versionProps["VERSION_CODE"] = code.toString()
    versionProps["BUILD_NUMBER"] = buildNum.toString()
    versionProps.store(FileOutputStream(versionPropsFile), null)
}

val appVersionCode = code
val appVersionName = "$versionPrefix.$buildNum"

android {
    namespace = "com.baverika.r_journal"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.baverika.r_journal.secure"
        minSdk = 26
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }
    
    
signingConfigs {
    create("release") {
        // Read signing configuration from environment variables first.
        // Fall back to ignored local key.properties for local builds.

        val signingProperties = Properties().apply {
            val propertiesFile = rootProject.file("key.properties")
            if (propertiesFile.exists()) {
                propertiesFile.inputStream().use { load(it) }
            }
        }

        fun signingValue(envName: String, propertyName: String): String? {
            return System.getenv(envName)?.takeIf { it.isNotBlank() }
                ?: signingProperties.getProperty(propertyName)?.takeIf { it.isNotBlank() }
        }

        val keystorePath = signingValue(
            "ANDROID_KEYSTORE_PATH",
            "storeFile"
        ) ?: "release-key.jks"

        storeFile = rootProject.file(keystorePath)

        storePassword = signingValue(
            "ANDROID_KEYSTORE_PASSWORD",
            "storePassword"
        )

        keyAlias = signingValue(
            "ANDROID_KEY_ALIAS",
            "keyAlias"
        )

        keyPassword = signingValue(
            "ANDROID_KEY_PASSWORD",
            "keyPassword"
        )
    }
}


    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
        isCoreLibraryDesugaringEnabled = true
    }

    kotlinOptions {
        jvmTarget = "1.8"
        freeCompilerArgs += listOf(
            "-opt-in=kotlin.RequiresOptIn",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi"
        )
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        // For Kotlin 1.9.24 → use Compose Compiler 1.5.11
        kotlinCompilerExtensionVersion = "1.5.11"
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    lint {
        // Workaround: AGP 8.7.x lintVitalAnalyzeRelease crashes with
        // IncompatibleClassChangeError in NonNullableMutableLiveDataDetector.
        // This lets the signed APK build succeed while the AGP bug is present.
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("com.google.accompanist:accompanist-flowlayout:0.34.0")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.9.0")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("io.coil-kt:coil-compose:2.4.0")

    // Jetpack Compose BOM (latest stable)
    implementation(platform("androidx.compose:compose-bom:2024.10.00"))

    // Compose core
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    // Icons
    implementation("androidx.compose.material:material-icons-extended")

    // Lifecycle + ViewModel
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")

    // Room
    implementation("androidx.room:room-runtime:2.6.1")
    implementation(libs.androidx.foundation)
    kapt("androidx.room:room-compiler:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")

    // DataStore for preferences
    implementation("androidx.datastore:datastore-preferences:1.0.0")

    // Gson (not needed - using JSON manually, but keeping for compatibility)
    implementation("com.google.code.gson:gson:2.10.1")

    // Accompanist
    implementation("com.google.accompanist:accompanist-systemuicontroller:0.34.0")

    // Tests
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.6.4")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    debugImplementation("androidx.compose.ui:ui-tooling")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.0.4")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.6.4")
    implementation("androidx.compose.material:material")
    implementation("androidx.biometric:biometric:1.2.0-alpha05")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
}
