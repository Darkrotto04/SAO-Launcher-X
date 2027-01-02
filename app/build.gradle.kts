plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.aincrad.launcher"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.aincrad.saolauncherx"
        minSdk = 26
        targetSdk = 35
        // Naik otomatis di setiap build GitHub Actions agar update selalu diterima.
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "1.0.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}-alpha"
        vectorDrawables { useSupportLibrary = true }
        // Dunia 3D (Godot) hanya dibangun untuk arm64 (Xiaomi 15 Ultra & ponsel modern)
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        // Keystore debug tetap (ada di repo) agar setiap build bertanda tangan sama
        // dan APK baru bisa dipasang di atas versi lama. Jangan dipakai untuk rilis Play Store.
        getByName("debug") {
            storeFile = file("sao-debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
            // hanya membuang kelas Compose yang tidak dipakai (ikon bawaan saja puluhan MB); kode lain utuh
            isMinifyEnabled = true
            proguardFiles("proguard-slim.pro")
        }
        release {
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
        // Pustaka Godot dikompilasi dengan Kotlin yang lebih baru
        freeCompilerArgs += listOf("-Xskip-metadata-version-check")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        // SoundPool memakai openRawResourceFd: file audio harus tidak dikompres di APK.
        noCompress.add("wav")
        // Proyek Godot memakai folder tersembunyi ".godot" (hasil impor): jangan diabaikan aapt.
        ignoreAssetsPattern = "!.svn:!.git:!.gitignore:!.ds_store:!*.scc:<dir>_*:!CVS:!thumbs.db:!picasa.ini:!*~"
    }

    sourceSets {
        // world.json (daftar paket dunia 3D) dan wajah kelas dari tools/make_world_packs.py
        getByName("main").assets.srcDirs("godot-assets")
    }

    packaging {
        // Dex tidak dikompres: patch delta (update dalam aplikasi) jadi jauh lebih kecil
        dex { useLegacyPackaging = false }
        // Pustaka native jarang berubah: dikompres supaya unduhan pertama kecil
        jniLibs { useLegacyPackaging = true }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)

    // Core & lifecycle
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Jetpack Compose
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Image loading (wallpaper/avatar)
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-video:2.7.0")

    // Aplikasi SAO: kamera & musik
    val cameraX = "1.4.1"
    implementation("androidx.camera:camera-core:$cameraX")
    implementation("androidx.camera:camera-camera2:$cameraX")
    implementation("androidx.camera:camera-lifecycle:$cameraX")
    implementation("androidx.camera:camera-view:$cameraX")
    implementation("androidx.camera:camera-video:$cameraX")
    implementation("androidx.camera:camera-extensions:$cameraX")
    // AI segmentasi orang (on-device, offline) untuk editor foto
    implementation("com.google.mlkit:segmentation-selfie:16.0.0-beta6")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    // Pemutar streaming andal (redirect, HLS radio)
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    // Proxy khusus browser (ProxyController)
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("androidx.media:media:1.7.0")

    // Dunia 3D: mesin Godot 4 sebagai pustaka Android (GodotFragment)
    implementation("org.godotengine:godot:4.5.1.stable")
    implementation("androidx.fragment:fragment-ktx:1.8.5")

    // Penyimpanan pengaturan launcher (nama player, tema, volume SFX, favorit)
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("junit:junit:4.13.2")
}
