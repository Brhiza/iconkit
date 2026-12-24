import java.io.File

plugins {
    id("com.android.application") version "8.13.0"
    id("org.jetbrains.kotlin.android") version "2.1.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.21"
}

val stageDir = file(providers.gradleProperty("toastStageDir").orElse(".gradle-stage").get())
val toastAppId = providers.gradleProperty("toastAppId").orElse("com.alice.toast").get()
val toastVersionCode = providers.gradleProperty("toastVersionCode").orElse("1").get().toInt()
val toastVersionName = providers.gradleProperty("toastVersionName").orElse("1.0.0").get()
val orangeVersion = "0.5.0-alpha03"

android {
    namespace = "com.alice.toast"
    compileSdk = 36

    defaultConfig {
        applicationId = toastAppId
        minSdk = 26
        targetSdk = 34
        versionCode = toastVersionCode
        versionName = toastVersionName
    }

    buildFeatures {
        compose = true
        buildConfig = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            isShrinkResources = false
            isCrunchPngs = false
            signingConfig = null
        }
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/*.kotlin_module",
                "DebugProbesKt.bin",
            )
        }
    }

    sourceSets {
        getByName("main") {
            manifest.srcFile(File(stageDir, "AndroidManifest.xml"))
            java.setSrcDirs(listOf("framework/src", "src", File(stageDir, "gen")))
            res.setSrcDirs(listOf(File(stageDir, "res")))
            assets.setSrcDirs(listOf(File(stageDir, "assets")))
        }
    }
}

dependencies {
    implementation("io.github.brhiza:orange-core:$orangeVersion")
    implementation("io.github.brhiza:orange-glass:$orangeVersion")
    implementation("io.github.brhiza:orange-ui:$orangeVersion")
    implementation("io.github.brhiza:orange-preference:$orangeVersion")
    implementation("io.github.brhiza:orange-navigation:$orangeVersion")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
}
