plugins { id("orbithash.spring-service") }

dependencies {
    implementation(project(":services:scenario-service:application"))
    implementation(project(":libs:contracts"))
    implementation(libs.spring.boot.starter.grpc.server)
    implementation(libs.spring.boot.starter.data.jdbc)
    implementation(libs.spring.boot.starter.flyway)
    runtimeOnly(libs.flyway.database.postgresql)
    runtimeOnly(libs.postgresql)
}
