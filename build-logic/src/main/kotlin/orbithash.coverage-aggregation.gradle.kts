plugins {
    // "base" cria a tarefa "check" no projeto raiz, que não aplica o plugin do Kotlin.
    base
    id("org.jetbrains.kotlinx.kover")
}

kover {
    reports {
        filters {
            excludes {
                packages("dev.orbithash.contracts.v1") // código gerado
                classes("*Application", "*ApplicationKt") // classes main
                packages("*.infrastructure.config") // beans e @ConfigurationProperties
                annotatedBy("org.springframework.context.annotation.Configuration")
            }
        }
        verify {
            rule("Cobertura mínima de linhas do projeto") {
                minBound(75)
            }
        }
    }
}

tasks.named("check") { dependsOn("koverVerify") }
