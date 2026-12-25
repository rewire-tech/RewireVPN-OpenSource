import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Step 26B-3B-3: package the prebuilt ARM64-only OpenVPN diagnostic library in
// debug builds only. The file is produced by
// third_party/build-openvpn3-arm64.ps1 and is intentionally not committed.
// Release builds never include it, and x86_64 devices never load it.
val openVpn3DiagnosticLibrary = layout.projectDirectory.file(
    "../third_party/build/openvpn3-arm64-v8a/libtahmidx_openvpn3.so",
)
val syncOpenVpn3DiagnosticLibrary = tasks.register<Copy>("syncOpenVpn3DiagnosticLibrary") {
    onlyIf { openVpn3DiagnosticLibrary.asFile.isFile }
    from(openVpn3DiagnosticLibrary)
    into(layout.buildDirectory.dir("generated/openvpn3JniLibs/arm64-v8a"))
}

// Production engine libraries: real ARM64 and ARM32 builds. Each ABI is copied
// only when its independently compiled library exists; no binary is renamed.
val engineAbis = listOf("arm64-v8a", "armeabi-v7a")
val syncOpenVpn3EngineLibraries = engineAbis.map { abi ->
    tasks.register<Copy>("syncOpenVpn3EngineLibrary${abi.replace("-", "")}") {
        val engineLibrary = layout.projectDirectory.file(
            "../third_party/build/openvpn3-$abi/libtahmidx_vpn_engine.so",
        )
        onlyIf { engineLibrary.asFile.isFile }
        from(engineLibrary)
        into(layout.buildDirectory.dir("generated/engineJniLibs/$abi"))
    }
}

android {
    val tahmidxApplicationId = providers.gradleProperty("tahmidxApplicationId")
        .getOrElse("com.tahmidx.vpn.community")

    namespace = "com.tahmidx.vpn"
    compileSdk = 35

    // Pinned in Step 26B-1 to the AGP 8.8 default NDK so the native toolchain is
    // reproducible and does not drift with locally installed NDK versions.
    ndkVersion = "27.0.12077973"

    defaultConfig {
        applicationId = tahmidxApplicationId
        minSdk = 26
        targetSdk = 35
        // Release identity. Local test builds may override these with
        // -PtahmidxVersionCode / -PtahmidxVersionName without touching the file.
        versionCode = providers.gradleProperty("tahmidxVersionCode").getOrElse("11").toInt()
        versionName = providers.gradleProperty("tahmidxVersionName").getOrElse("0.9.0")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Step 26B-1 JNI smoke test: only the two ABIs we can build and inspect.
        externalNativeBuild {
            cmake {
                arguments += "-DANDROID_STL=c++_static"
            }
        }
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    // Release signing material is never stored in this repository. The build reads a
    // local properties file (storeFile/storePassword/keyAlias/keyPassword) from the path
    // supplied by -PtahmidxSigningProperties=... or TAHMIDX_SIGNING_PROPERTIES. Without
    // it the release variant stays unsigned, which is the safe default.
    val signingPropertiesFile = providers.gradleProperty("tahmidxSigningProperties")
        .orElse(providers.environmentVariable("TAHMIDX_SIGNING_PROPERTIES"))
        .map { rootProject.file(it) }
        .orNull
        ?.takeIf { it.isFile }
    val releaseSigning = signingPropertiesFile?.let { propertiesFile ->
        Properties().apply { propertiesFile.inputStream().use { load(it) } }
    }

    signingConfigs {
        if (releaseSigning != null) {
            create("release") {
                storeFile = file(releaseSigning.getProperty("storeFile"))
                storePassword = releaseSigning.getProperty("storePassword")
                keyAlias = releaseSigning.getProperty("keyAlias")
                keyPassword = releaseSigning.getProperty("keyPassword")
                // v1 is required for the in-app updater already installed on
                // Android 8.0/8.1 (API 26–27): its legacy
                // getPackageArchiveInfo(GET_SIGNATURES) path can only read a JAR
                // signature from the downloaded archive. v2/v3 remain enabled and
                // are what Android 7+ actually uses to install; adding v1 does not
                // weaken verification and uses the same signing certificate.
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    // Debug-only diagnostic library; release builds never see this directory.
    sourceSets.getByName("debug").jniLibs.srcDir(
        layout.buildDirectory.dir("generated/openvpn3JniLibs").get().asFile,
    )

    // Production engine (arm64-v8a only), packaged when built.
    sourceSets.getByName("main").jniLibs.srcDir(
        layout.buildDirectory.dir("generated/engineJniLibs").get().asFile,
    )

    buildTypes {
        debug {
            // Cleartext is allowed for local development only; the debug manifest
            // enables it explicitly. Release builds keep cleartext disabled.
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    // Step 26B-1 smoke test only; no OpenVPN source is added yet.
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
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
}

/*
 * Production packaging must not advertise x86_64: the JNI smoke library exists
 * only for local emulator diagnostics and no x86 VPN engine is shipped. Debug
 * builds keep it; release packaging drops the entire directory so the APK's
 * native-code list is exactly the supported ARM architectures.
 */
androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.packaging.jniLibs.excludes.add("lib/x86_64/**")
        // Diagnostic smoke library is debug-only and must never ship.
        variant.packaging.jniLibs.excludes.add("lib/**/libtahmidx_jni_smoke.so")
    }
}

// Copy the prebuilt libraries before JNI folders are merged.
tasks.configureEach {
    if (name.startsWith("merge") && name.endsWith("JniLibFolders")) {
        dependsOn(syncOpenVpn3DiagnosticLibrary)
        dependsOn(syncOpenVpn3EngineLibraries)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.datastore:datastore-preferences:1.1.2")
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
