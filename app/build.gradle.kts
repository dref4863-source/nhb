plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

/*
 * FIRMA ESTABLE
 * Si el workflow aporta las propiedades KEYSTORE_* (desde los Secrets) se firma
 * con el keystore propio, de modo que todos los builds son actualizables entre si
 * (pm install -r sin desinstalar). Si no, se cae a la clave de debug.
 */
val ksPath: String? = findProperty("KEYSTORE_PATH") as String?
val ksPassword: String? = findProperty("KEYSTORE_PASSWORD") as String?
val ksAlias: String? = findProperty("KEY_ALIAS") as String?
val ksKeyPassword: String? = findProperty("KEY_PASSWORD") as String?
val hasKeystore = ksPath != null && file(ksPath).exists()

android {
    namespace = "com.dref.nhb"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.dref.nhb"
        minSdk = 24
        targetSdk = 34
        versionCode = 90
        versionName = "0.9.0"
    }

    if (hasKeystore) {
        signingConfigs {
            create("firma") {
                storeFile = file(ksPath!!)
                storePassword = ksPassword
                keyAlias = ksAlias
                keyPassword = ksKeyPassword
            }
        }
    }

    buildTypes {
        release {
            /*
             * MINIFICACION ACTIVADA (esto es lo que hace pequena la app).
             *  - isMinifyEnabled  : R8 elimina el codigo que no se usa.
             *  - isShrinkResources: quita los recursos que no se usan.
             *  - isDebuggable=false: nada de instrumentacion de pruebas.
             */
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasKeystore) signingConfigs.getByName("firma")
                            else signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

/*
 * DEPENDENCIAS MINIMAS (v0.8.0):
 * Se ha ELIMINADO por completo Jetpack Compose (ui, material3 y
 * material-icons-extended). Compose + los iconos añadian ~40 MB de codigo al
 * APK. La interfaz ahora se construye con las VISTAS nativas de Android
 * (0 MB extra) desde MainActivity.
 *
 * Queda solo:
 *  - core-ktx       : utilidades basicas de Kotlin (pequena).
 *  - shizuku api y provider : para leer /dev/input (captura de Bixby).
 */
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
