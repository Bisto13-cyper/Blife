// Release signing is optional: it is only wired when the four values below are supplied
// (CI passes them from repository secrets). Nothing is committed and no keystore lives in the repo.
val releaseStoreFile: String? =
    (project.findProperty("blife.storeFile") as String?) ?: System.getenv("BLIFE_STORE_FILE")
val releaseStorePassword: String? =
    (project.findProperty("blife.storePassword") as String?) ?: System.getenv("BLIFE_STORE_PASSWORD")
val releaseKeyAlias: String? =
    (project.findProperty("blife.keyAlias") as String?) ?: System.getenv("BLIFE_KEY_ALIAS")
val releaseKeyPassword: String? =
    (project.findProperty("blife.keyPassword") as String?) ?: System.getenv("BLIFE_KEY_PASSWORD")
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
        versionCode = 11
        versionName = "0.11.1"
    }

    signingConfigs {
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
        release {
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

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.all {
            it.maxHeapSize = "320m"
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
