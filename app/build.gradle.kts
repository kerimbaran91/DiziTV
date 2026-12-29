plugins { id("com.android.application") }
android {
    namespace = "com.kerim.dizitv"
    compileSdk = 35
    defaultConfig { applicationId = "com.kerim.dizitv"; minSdk = 23; targetSdk = 34; versionCode = 28; versionName = "2.12.2" }
    // Signiert wird ausserhalb: der Schluessel gehoert nicht in dieses oeffentliche Projekt.
    buildTypes { release { isMinifyEnabled = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard.pro") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
    // Schrifterkennung gepackt mitliefern, sonst wird die App sehr gross
    packaging { jniLibs { useLegacyPackaging = true } }
    lint { abortOnError = false; checkReleaseBuilds = false }
}
dependencies {
    implementation("androidx.media3:media3-exoplayer:1.5.0")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.0")
    implementation("androidx.media3:media3-exoplayer-dash:1.5.0")
    implementation("androidx.media3:media3-exoplayer-smoothstreaming:1.5.0")
    implementation("androidx.media3:media3-ui:1.5.0")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.zxing:core:3.5.3")
}
