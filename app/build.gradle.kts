import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    jacoco
}

// Host del backend. Orden de prioridad:
//   1) backend.host en local.properties (cada desarrollador, no se sube a Git)
//   2) tactical.backendHost en gradle.properties (valor del repositorio)
//   3) 10.0.2.2, que es el localhost del PC visto desde el emulador.
val localProps = Properties().apply {
    val archivo = rootProject.file("local.properties")
    if (archivo.exists()) archivo.inputStream().use { load(it) }
}
val backendHost: String = localProps.getProperty("backend.host")
    ?: (project.findProperty("tactical.backendHost") as String?)
    ?: "10.0.2.2"
val backendScheme: String = localProps.getProperty("backend.scheme")
    ?: (project.findProperty("tactical.backendScheme") as String?)
    ?: "http"
fun urlServicio(puerto: Int) = "\"$backendScheme://$backendHost:$puerto/\""

android {
    namespace = "cl.tacticaldev.visitas"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "cl.tacticaldev.visitas"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "URL_EQUIPOS", urlServicio(8081))
        buildConfigField("String", "URL_VISITAS", urlServicio(8082))
        buildConfigField("String", "URL_USUARIOS", urlServicio(8083))
    }

    signingConfigs {
        create("release") {
            storeFile = file("../entrega/tacticaldev.jks")
            storePassword = "tactical123"
            keyAlias = "tacticaldev"
            keyPassword = "tactical123"
            enableV1Signing = true
            enableV2Signing = true
        }
    }

    buildTypes {
        debug {
            // Instrumenta las pruebas unitarias para medir cobertura con JaCoCo.
            enableUnitTestCoverage = true
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    testOptions {
        // android.util.Log y similares devuelven valores por defecto en pruebas JVM.
        unitTests.isReturnDefaultValues = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.kotlinx.coroutines.android)
    // --- Room (persistencia local y modo sin conexión) ---
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    // --- Retrofit (conexión con microservicios) ---
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)

    // --- ViewModel para Compose ---
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // --- Navegación e íconos ---
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material.icons.core)

    // --- Lo que ya traía el proyecto ---
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
}

// ---------- Cobertura de pruebas (JaCoCo) ----------
// .\gradlew.bat coberturaUnitaria  ->  app/build/reports/jacoco/coberturaUnitaria/html/index.html
//
// Se excluye solo lo que no tiene lógica propia o que necesita un dispositivo
// Android para probarse (se verifica a mano o con pruebas instrumentadas):
//   - Pantallas Compose (ui/**), tema, navegación y MainActivity.
//   - Código generado: BuildConfig, R, implementaciones de Room (*_Impl).
//   - AppDatabase y ApiClient: solo construyen Room y Retrofit.
//   - ConectividadAndroid: envuelve ConnectivityManager del sistema.
// ViewModels, repositorios, sesión, errores, validaciones, permisos por
// perfil, interceptor y modelos quedan incluidos.
// Para ver la cifra sin ninguna exclusión (incluye las pantallas):
//   .\gradlew.bat coberturaUnitaria -PcoberturaCompleta
val coberturaCompleta = providers.gradleProperty("coberturaCompleta").isPresent
val exclusionesCobertura = if (coberturaCompleta) listOf("**/R.class", "**/R$*.class", "**/BuildConfig.*") else listOf(
    "**/R.class", "**/R$*.class", "**/BuildConfig.*", "**/Manifest*.*",
    "**/ui/**", "**/navegacion/**", "**/MainActivity*.*",
    "**/*_Impl*.*", "**/data/local/AppDatabase*.*",
    "**/network/ApiClient*.*", "**/util/ConectividadAndroid*.*",
    "**/ComposableSingletons*.*"
)

tasks.register<JacocoReport>("coberturaUnitaria") {
    group = "verification"
    description = "Ejecuta las pruebas unitarias y genera el reporte de cobertura."
    dependsOn("testDebugUnitTest")

    reports {
        html.required.set(true)
        xml.required.set(true)
    }
    classDirectories.setFrom(
        fileTree(layout.buildDirectory.dir("intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes")) {
            exclude(exclusionesCobertura)
        }
    )
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(
        fileTree(layout.buildDirectory) { include("outputs/unit_test_code_coverage/debugUnitTest/*.exec") }
    )
}

