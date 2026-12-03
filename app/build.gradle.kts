import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "br.com.ponto"
    compileSdk = 35

    defaultConfig {
        applicationId = "br.com.ponto"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    // Assinatura do APK da loja: senhas no local.properties (fora do git) ou em variáveis de ambiente.
    // Import no topo: dentro de android { }, "java" é a extensão do Gradle, não o pacote.
    val segredos = Properties().apply {
        rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
    }
    fun segredo(chave: String, env: String): String? = segredos.getProperty(chave) ?: System.getenv(env)

    signingConfigs {
        create("release") {
            segredo("ponto.keystore", "PONTO_KEYSTORE")?.let { storeFile = file(it) }
            storePassword = segredo("ponto.keystore.senha", "PONTO_KEYSTORE_SENHA")
            keyAlias = segredo("ponto.chave.alias", "PONTO_CHAVE_ALIAS")
            keyPassword = segredo("ponto.chave.senha", "PONTO_CHAVE_SENHA")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Sem keystore configurado o release sai sem assinatura (o debug continua funcionando).
            signingConfig = signingConfigs.getByName("release").takeIf { it.storeFile != null }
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
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.04.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    val camerax = "1.4.2"
    implementation("androidx.camera:camera-camera2:$camerax")
    implementation("androidx.camera:camera-lifecycle:$camerax")
    implementation("androidx.camera:camera-view:$camerax")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
}
