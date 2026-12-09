import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Firebase: el plugin solo se aplica cuando existe app/google-services.json
// (se descarga de la consola de Firebase). Sin ese archivo la app compila igual
// y, en el build debug, inicia sesión directamente con POST /api/auth/login.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// local.properties NO se sube a GitHub. Para probar contra el backend local agregue:
//   biocompost.baseUrl=http://10.0.2.2:8000/
val propiedadesLocales = Properties().apply {
    val archivo = rootProject.file("local.properties")
    if (archivo.exists()) archivo.inputStream().use { load(it) }
}
val urlProduccion = "https://biocompost-api.onrender.com/"
val urlDebug = propiedadesLocales.getProperty("biocompost.baseUrl", urlProduccion)
    .let { if (it.endsWith("/")) it else "$it/" }

android {
    namespace = "com.biocompost.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.biocompost.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        debug {
            buildConfigField("String", "BASE_URL", "\"$urlDebug\"")
        }
        release {
            // Sin R8/minify: evita que se rompan los DTO que Gson llena por reflexión.
            isMinifyEnabled = false
            buildConfigField("String", "BASE_URL", "\"$urlProduccion\"")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
    }

    testOptions {
        // Permite usar clases como android.util.Log en las pruebas JUnit locales.
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)

    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)

    implementation(libs.material)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.navigation.fragment)
    implementation(libs.navigation.ui)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.livedata)
    implementation(libs.swiperefreshlayout)

    testImplementation(libs.junit)
}
