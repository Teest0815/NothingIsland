plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Plugin "Essential-Taste". Wird nicht installiert, sondern vom Plugin-Store der App geladen (Plugin-Essential.apk im Release).
android {
    namespace = "dev.nothingisland.plugin.essential"
    compileSdk = 34

    defaultConfig {
        applicationId = "dev.nothingisland.plugin.essential"
        minSdk = 29
        targetSdk = 34
        // gleiche Nummerierung wie die App, damit der Store Versionen vergleichen kann
        val run = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionCode = run
        versionName = "1.$run"
    }

    // gleicher Schlüssel wie die App (siehe app/build.gradle.kts), sonst lehnt die App das Plugin ab
    val ksFile = System.getenv("KEYSTORE_FILE")
    val ksPass = System.getenv("KEYSTORE_PASSWORD")
    signingConfigs {
        if (ksFile != null && ksPass != null) {
            create("shared") {
                storeFile = file(ksFile)
                storePassword = ksPass
                keyAlias = "nothingisland"
                keyPassword = ksPass
            }
        }
    }
    val appSigning = signingConfigs.findByName("shared") ?: signingConfigs.getByName("debug")

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = appSigning
        }
        debug { signingConfig = appSigning }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    // die Schnittstelle liegt in der App und darf nicht ins Plugin gepackt werden
    compileOnly(project(":plugin-api"))
}
