import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    jacoco
}

kotlin {
    // ---------- iOS (se compila en una Mac con Xcode) ----------
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    // ---------- Android ----------
    android {
        namespace = "pe.edu.upeu.megafarma.app.shared"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
        // Pruebas unitarias en la JVM local (no requieren emulador).
        withHostTestBuilder {
        }.configure {
            isIncludeAndroidResources = true
        }
    }

    // ---------- Web (Kotlin/Wasm en el navegador) ----------
    // El mismo codigo Compose de commonMain se ejecuta como pagina web.
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName = "megafarmaWeb"
        browser {
            commonWebpackConfig {
                outputFileName = "megafarmaWeb.js"
                // Puerto 5173: es uno de los origenes que el backend permite por CORS.
                devServer = (devServer ?: org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpackConfig.DevServer()).apply {
                    port = 5173
                }
            }
        }
        binaries.executable()
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.resources)
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            // Inyeccion de dependencias
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            // Cliente HTTP + JSON
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.contentNegotiation)
            implementation(libs.ktor.client.logging)
            implementation(libs.ktor.serialization.json)
            implementation(libs.kotlinx.serialization.json)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.koin.android)
            implementation(libs.compose.uiToolingPreview)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        wasmJsMain.dependencies {
            implementation(libs.ktor.client.js)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
        // Pruebas de interfaz (Compose) en la JVM local con Robolectric.
        val androidHostTest by getting {
            dependencies {
                implementation(libs.androidx.compose.ui.test.junit4)
                implementation(libs.androidx.compose.ui.test.manifest)
                implementation(libs.androidx.test.ext.junit)
                implementation(libs.robolectric)
            }
        }
    }
}

compose.resources { packageOfResClass = "pe.edu.upeu.megafarma.app.recursos" }

// ---------------------------------------------------------------------------
// Cobertura de pruebas (JaCoCo sobre las pruebas unitarias del cliente).
// Kover no reconoce el plugin de librería KMP de AGP 9, por eso se usa JaCoCo.
// ---------------------------------------------------------------------------
jacoco {
    toolVersion = "0.8.13"
}

tasks.withType<Test>().configureEach {
    extensions.configure<org.gradle.testing.jacoco.plugins.JacocoTaskExtension> {
        isEnabled = true
        // Robolectric define las clases en su propio cargador, sin "code source":
        // sin esta opcion JaCoCo ignora todo lo que ejecutan las pruebas de UI.
        isIncludeNoLocationClasses = true
        includes = mutableListOf("pe.edu.upeu.megafarma.*")
    }
}

tasks.register<org.gradle.testing.jacoco.tasks.JacocoReport>("cobertura") {
    group = "verification"
    description = "Genera el reporte de cobertura de las pruebas unitarias (JVM) del cliente."
    dependsOn("testAndroidHostTest")
    reports {
        xml.required.set(true)
        html.required.set(true)
        csv.required.set(false)
    }
    executionData.setFrom(layout.buildDirectory.file("jacoco/testAndroidHostTest.exec"))
    classDirectories.setFrom(
        files(layout.buildDirectory.dir("classes/kotlin/android/main")).asFileTree.matching {
            exclude(
                "**/R.class",
                "**/R\$*.class",
                "**/BuildConfig.*",
                "**/generated/**",
                "**/*\$ComposableSingletons*"
            )
        }
    )
    sourceDirectories.setFrom(files("src/commonMain/kotlin", "src/androidMain/kotlin"))
}
