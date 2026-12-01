import java.io.FileInputStream
import java.util.Properties

// P3.3 paso 1: la contraseña de la firma se lee de claves.properties,
// que está en la raíz del proyecto y git ignora.
val propsClaves = Properties().apply {
    val fichero = rootProject.file("claves.properties")
    if (fichero.exists()) load(FileInputStream(fichero))
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)

    id("org.jetbrains.kotlin.plugin.serialization") version "2.2.10"
    id("com.google.devtools.ksp") version "2.2.10-2.0.2"
}

android {
    namespace = "es.uma.fichin"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "es.uma.fichin"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("publicacion") {
            storeFile = rootProject.file(
                propsClaves.getProperty("almacen") ?: "claves-practica.jks"
            )
            storePassword = propsClaves.getProperty("clave_almacen")
            keyAlias = propsClaves.getProperty("alias")
            keyPassword = propsClaves.getProperty("clave_alias")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("publicacion")

            // Viene generado y con la optimizacion YA ACTIVADA, limitada a las
            // librerias. Se apaga aqui a proposito: el paso 6 la enciende entera
            // y compara los dos artefactos.
            // optimization {
            //     enable = true
            //     packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            // }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true   // P3.3: hace falta para BuildConfig.DEBUG (paso 5b)
    }
}
dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.retrofit.core)
    implementation(libs.retrofit.kotlinx.serialization)

    implementation(libs.okhttp.core)
    implementation(libs.okhttp.logging)

    implementation(libs.kotlinx.serialization.json)

    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.androidx.navigation.compose)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.biometric)
    implementation(libs.fragment.ktx)
}