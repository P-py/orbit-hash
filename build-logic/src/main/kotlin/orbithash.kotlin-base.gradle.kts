import dev.orbithash.build.lib
import dev.orbithash.build.libs
import dev.orbithash.build.version
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlinx.kover")
    id("org.jlleitschuh.gradle.ktlint")
}

// Nome de artefato único por módulo (evita dois "domain.jar" no mesmo classpath).
base.archivesName.set(path.removePrefix(":").replace(":", "-"))

java {
    sourceCompatibility = JavaVersion.toVersion(libs.version("java"))
    targetCompatibility = JavaVersion.toVersion(libs.version("java"))
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.fromTarget(libs.version("java")))
        allWarningsAsErrors.set(true)
        freeCompilerArgs.addAll("-Xjsr305=strict")
    }
}

dependencies {
    implementation(platform(libs.lib("spring-boot-bom")))
    testImplementation(libs.lib("kotlin-test-junit5"))
    testImplementation(libs.lib("junit-jupiter"))
    testImplementation(libs.lib("mockk"))
    testImplementation(libs.lib("kotlinx-coroutines-test"))
    testRuntimeOnly(libs.lib("junit-platform-launcher"))
}

ktlint {
    filter { exclude { it.file.path.contains("${File.separator}build${File.separator}") } }
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    testLogging {
        events("failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}
