plugins { id("orbithash.spring-service") }

dependencies {
    implementation(project(":services:coordinator:application"))
    implementation(project(":libs:contracts"))
    implementation(libs.spring.boot.starter.grpc.server)
    implementation(libs.spring.boot.starter.grpc.client)
    implementation(libs.spring.boot.starter.rabbitmq)
}
