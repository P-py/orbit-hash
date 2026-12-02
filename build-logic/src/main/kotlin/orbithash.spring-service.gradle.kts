import dev.orbithash.build.lib
import dev.orbithash.build.libs
import org.springframework.boot.gradle.tasks.bundling.BootJar

plugins {
    id("orbithash.kotlin-base")
    id("org.jetbrains.kotlin.plugin.spring")
    id("org.springframework.boot")
}

dependencies {
    implementation(libs.lib("spring-boot-starter"))
    implementation(libs.lib("kotlin-reflect"))
    implementation(libs.lib("kotlinx-coroutines-core"))
}

// Nome fixo para o Dockerfile copiar sem depender de versão.
tasks.named<BootJar>("bootJar") { archiveFileName.set("app.jar") }
tasks.named<Jar>("jar") { enabled = false }
