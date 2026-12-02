plugins {
    // Se declaran aqui una sola vez para que todos los modulos usen la misma version.
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidMultiplatformLibrary) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    id("org.sonarqube") version "7.6.0.18749"
}

sonar {
    properties {
        property("sonar.projectKey", "megafarma-app")
        property("sonar.projectName", "Megafarma App")
        property("sonar.projectVersion", "1.4.0")
        property("sonar.host.url", "http://localhost:9000")
        property("sonar.exclusions", "**/build/**,**/generated/**,**/iosApp/**")
        // Fuentes y pruebas del proyecto KMP las detecta el plugin;
        // solo se declara el reporte que genera la tarea :shared:cobertura (JaCoCo).
        property(
            "sonar.coverage.jacoco.xmlReportPaths",
            file("shared/build/reports/jacoco/cobertura/cobertura.xml").absolutePath
        )
        // Reportes JUnit de la misma tarea, para que el panel muestre las 226 pruebas.
        property(
            "sonar.junit.reportPaths",
            file("shared/build/test-results/testAndroidHostTest").absolutePath
        )
    }
}
