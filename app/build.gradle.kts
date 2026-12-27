plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.hilt)
    alias(libs.plugins.legacy.kapt)
}

android {
    namespace = "com.example.jarviz"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.example.jarviz"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.1.3"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Add NDK configuration for C++
        externalNativeBuild {
            cmake {
                cppFlags("-std=c++17")
            }
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    buildFeatures {
        compose = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.constraintlayout)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    debugImplementation(libs.androidx.ui.tooling)
    implementation(libs.androidx.material3)
    implementation("androidx.compose.material:material")
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    // ML Kit GenAI Prompt API for AICore / Gemini Nano
    implementation("com.google.mlkit:genai-prompt:1.0.0")
    // Vosk: komplett offline laufende Sprach-zu-Text-Engine (CPU, ohne AICore/GMS) —
    // funktioniert auf JEDEM Gerät. Deutsch-/Englisch-Modelle werden vom Nutzer in
    // den Einstellungen verwaltet (Download/Deinstallation), siehe VoskModelProvider.
    implementation("com.alphacephei:vosk-android:0.3.75")
    // ML Kit Text Recognition (on-device, gebündelt) für OCR von Fotos/PDFs an Text-Modellen
    implementation("com.google.mlkit:text-recognition:16.0.1")
    // PdfBox-Android: echte Textextraktion aus Text-PDFs (ganzes Dokument, keine Seitenlimits)
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    // Apache POI für Word/Excel/PowerPoint (sowohl moderne OOXML als auch alte Binärformate .doc/.xls/.ppt)
    implementation("org.apache.poi:poi:5.2.3")
    implementation("org.apache.poi:poi-ooxml:5.2.3")
    implementation("org.apache.poi:poi-scratchpad:5.2.3")

    // Hilt
    implementation(libs.hilt.android)
    kapt(libs.hilt.compiler)

    testImplementation(libs.junit)
    // Echtes org.json für Unit-Tests (sonst liefern die gemockten android.jar-StubMethods null/0)
    testImplementation("org.json:json:20231013")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.manifest)
    implementation(libs.jsoup)
    // Coil für asynchrones Laden von Web-Bildern im Chat
    implementation("io.coil-kt:coil-compose:2.7.0")
}
