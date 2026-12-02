plugins { id("orbithash.coverage-aggregation") }

dependencies {
    // Todos os módulos com código próprio entram no relatório agregado.
    listOf(
        ":libs:shared-kernel",
        ":libs:physics",
        ":libs:contracts",
        ":services:coordinator:domain",
        ":services:coordinator:application",
        ":services:coordinator:infrastructure",
        ":services:worker:application",
        ":services:worker:infrastructure",
        ":services:scenario-service:domain",
        ":services:scenario-service:application",
        ":services:scenario-service:infrastructure",
        ":services:event-detector:domain",
        ":services:event-detector:application",
        ":services:event-detector:infrastructure",
        ":services:gateway:application",
        ":services:gateway:infrastructure",
    ).forEach { kover(project(it)) }
}
