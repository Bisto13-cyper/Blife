// Signing, in two separate worlds.
//
// Debug: CI decodes DEBUG_KEYSTORE_BASE64 into keystore/debug.keystore and points DEBUG_STORE_FILE
// at it. When that file is not there (a plain local build), Gradle's own debug keystore is used, so
// `./gradlew assembleDebug` keeps working with no secrets at all.
//
// Release: only wired when the four RELEASE_* values are supplied (CI passes them from repository
// secrets). The older BLIFE_* names still work. Nothing is committed and no keystore lives in the
// repo.
fun envOrProperty(env: String, property: String): String? =
    System.getenv(env) ?: (project.findProperty(property) as String?)

val debugStoreFile: String? =
    System.getenv("DEBUG_STORE_FILE") ?: "keystore/debug.keystore".takeIf { file(it).exists() }
val debugStorePassword: String = System.getenv("DEBUG_KEYSTORE_PASSWORD") ?: "android"
val debugKeyAlias: String = System.getenv("DEBUG_KEY_ALIAS") ?: "androiddebugkey"
val debugKeyPassword: String = System.getenv("DEBUG_KEY_PASSWORD") ?: "android"

val releaseStoreFile: String? =
    envOrProperty("RELEASE_STORE_FILE", "blife.storeFile") ?: System.getenv("BLIFE_STORE_FILE")
val releaseStorePassword: String? =
    envOrProperty("RELEASE_KEYSTORE_PASSWORD", "blife.storePassword") ?: System.getenv("BLIFE_STORE_PASSWORD")
val releaseKeyAlias: String? =
    envOrProperty("RELEASE_KEY_ALIAS", "blife.keyAlias") ?: System.getenv("BLIFE_KEY_ALIAS")
val releaseKeyPassword: String? =
    envOrProperty("RELEASE_KEY_PASSWORD", "blife.keyPassword") ?: System.getenv("BLIFE_KEY_PASSWORD")
// Two separate versions, on purpose. The debug build keeps counting where it is, and the release
// line starts its own life at 0.1 / code 1 and grows on its own.
val debugVersionCode = 85
val debugVersionName = "0.69.3"
val releaseVersionCode = 1
val releaseVersionName = "0.1"

val hasReleaseSigning: Boolean =
    releaseStoreFile != null && releaseStorePassword != null &&
        releaseKeyAlias != null && releaseKeyPassword != null

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.blife_os.bisto"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.blife_os.bisto"
        minSdk = 26
        targetSdk = 35
        versionCode = debugVersionCode
        versionName = debugVersionName
    }

    signingConfigs {
        // Gradle already has a signing config called "debug": point it at his key instead of
        // adding a second one.
        if (debugStoreFile != null) {
            getByName("debug") {
                storeFile = file(debugStoreFile)
                storePassword = debugStorePassword
                keyAlias = debugKeyAlias
                keyPassword = debugKeyPassword
            }
        }
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            // The debug build is its own app: it installs next to the release one instead of
            // fighting it, and the two can never overwrite each other's data.
            applicationIdSuffix = ".debug"
            // Static shortcuts (G13) name their target package in XML;
            // it must follow the applicationId or the shortcut is dead.
            resValue("string", "shortcut_target_package", "com.blife_os.bisto.debug")
        }
        release {
            resValue("string", "shortcut_target_package", "com.blife_os.bisto")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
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
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    lint {
        // A lint error fails the build: that rule is the reason 0.14.1 exists.
        abortOnError = true
        warningsAsErrors = false
        // Only this module's own sources, which is what the check is for.
        checkDependencies = false
        // The checks that matter are about the app that ships. Analysing the test sources doubles
        // the work and has never found anything the main sources did not already show.
        checkTestSources = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.all {
            it.maxHeapSize = "320m"
        }
    }
}

// Each build type carries its own version number: the debug line is the daily
// build (0.49.1 / code 53); the release line is its own (0.1 / code 1).
androidComponents {
    onVariants { variant ->
        val isRelease = variant.buildType == "release"
        variant.outputs.forEach { output ->
            output.versionCode?.set(if (isRelease) releaseVersionCode else debugVersionCode)
            output.versionName?.set(if (isRelease) releaseVersionName else debugVersionName)
        }
    }
}

// Room writes the schema of every version here. Commit it: a migration is written against this file.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment.ktx)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

}
