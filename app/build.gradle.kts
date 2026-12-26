plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.kapt")
}

// Las listas en vivo necesitan un proyecto Firebase propio. Si está su archivo, la app las incluye;
// si no, se compila sin Firebase y sin permiso de Internet.
val withFirebase = file("google-services.json").exists()
if (withFirebase) apply(plugin = "com.google.gms.google-services")

android {
    namespace = "ar.com.listadomestica"
    compileSdk = 35
    defaultConfig {
        applicationId = "ar.com.listadomestica"
        minSdk = 26
        targetSdk = 35
        // En GitHub Actions el número sube solo, así cada APK actualiza al anterior.
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "0.9.1"
        // Solo las pruebas (-PfirebaseSimulado) hablan sin cifrar, con un Firebase local.
        manifestPlaceholders["cleartext"] = project.hasProperty("firebaseSimulado").toString()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // La clave de firma no está en el repositorio: la pone GitHub desde sus secretos, solo al
    // publicar (ver firma/crear-firma.sh). Sin ella se firma con la de pruebas de cada máquina.
    val keystore = System.getenv("FIRMA_ARCHIVO")
    signingConfigs {
        if (keystore != null) create("publica") {
            storeFile = file(keystore)
            storePassword = System.getenv("FIRMA_CLAVE")
            keyAlias = "lista-domestica"
            keyPassword = System.getenv("FIRMA_CLAVE")
        }
    }
    buildTypes {
        release { signingConfig = signingConfigs.getByName(if (keystore != null) "publica" else "debug") }
    }
    sourceSets["main"].java.srcDir(if (withFirebase) "src/conFirebase/java" else "src/sinFirebase/java")
    buildFeatures { compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.15" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isIncludeAndroidResources = true }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.core:core-remoteviews:1.1.0") // la lista del widget
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    // Listas en vivo. Sin Analytics a propósito.
    if (withFirebase) {
        implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
        implementation("com.google.firebase:firebase-auth")
        implementation("com.google.firebase:firebase-appcheck-playintegrity")
        implementation("com.google.firebase:firebase-firestore")
        implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
    }
    kapt("androidx.room:room-compiler:2.6.1")
    testImplementation("junit:junit:4.13.2")
    // Robolectric prueba la base de datos sin emulador; la pantalla se prueba en androidTest.
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core-ktx:1.6.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
