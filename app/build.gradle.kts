import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

// Misma firma que las otras apps (keystore/, nunca se sube): las versiones nuevas se instalan encima sin perder datos.
val firmaProps = Properties().apply {
    val f = rootProject.file("keystore/firma.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "es.pintamundo"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "es.pintamundo"
        minSdk = 26
        targetSdk = 37
        versionCode = 4
        versionName = "1.0.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (firmaProps.isNotEmpty()) {
            create("propia") {
                storeFile = rootProject.file(firmaProps.getProperty("storeFile"))
                storePassword = firmaProps.getProperty("storePassword")
                keyAlias = firmaProps.getProperty("keyAlias")
                keyPassword = firmaProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("propia") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += setOf("META-INF/{AL2.0,LGPL2.1}", "META-INF/LICENSE*", "META-INF/NOTICE*")
        }
    }

    testOptions {
        unitTests.all {
            // Las pruebas de la biblioteca leen los dibujos de los assets de la app.
            it.systemProperty("assets", file("src/main/assets").absolutePath)
            it.systemProperty("vistas", layout.buildDirectory.dir("vistas").get().asFile.absolutePath)
        }
    }
}

// 1.0.2: sin keystore/firma.properties la release salía firmada con la clave de depuración y no se instalaba encima.
tasks.configureEach {
    if (name == "assembleRelease" || name == "bundleRelease") {
        doFirst { check(firmaProps.isNotEmpty()) { "Falta keystore/firma.properties: la release tiene que ir con la firma propia" } }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")

    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    // Girar bien las fotos de la cámara al importarlas (orientación EXIF)
    implementation("androidx.exifinterface:exifinterface:1.4.1")
    // Imprimir un dibujo
    implementation("androidx.print:print:1.0.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20260814")
}
