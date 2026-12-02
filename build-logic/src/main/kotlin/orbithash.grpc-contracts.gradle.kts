import com.google.protobuf.gradle.id
import dev.orbithash.build.artifact
import dev.orbithash.build.lib
import dev.orbithash.build.libs

plugins {
    id("orbithash.kotlin-base")
    id("com.google.protobuf")
}

dependencies {
    api(platform(libs.lib("grpc-bom")))
    api(platform(libs.lib("protobuf-bom")))
    api(libs.lib("grpc-protobuf"))
    api(libs.lib("grpc-stub"))
    api(libs.lib("grpc-kotlin-stub"))
    api(libs.lib("protobuf-java"))
    api(libs.lib("protobuf-kotlin"))
    api(libs.lib("kotlinx-coroutines-core"))
}

protobuf {
    protoc { artifact = libs.artifact("protoc") }
    plugins {
        id("grpc") { artifact = libs.artifact("protoc-gen-grpc-java") }
        id("grpckt") { artifact = libs.artifact("protoc-gen-grpc-kotlin") + ":jdk8@jar" }
    }
    generateProtoTasks {
        all().configureEach {
            plugins {
                id("grpc")
                id("grpckt")
            }
            builtins { id("kotlin") }
        }
    }
}

// Código gerado: sem ktlint e sem "avisos como erros".
kotlin { compilerOptions { allWarningsAsErrors.set(false) } }
ktlint { filter { exclude { it.file.path.contains("generated") } } }
