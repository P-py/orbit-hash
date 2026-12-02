plugins { id("orbithash.spring-service") }

dependencies {
    implementation(project(":services:gateway:application"))
    implementation(project(":libs:contracts"))
    implementation(libs.spring.boot.starter.webmvc)
    implementation(libs.spring.boot.starter.websocket)
    implementation(libs.spring.boot.starter.rabbitmq)
    implementation(libs.spring.boot.starter.grpc.client)
    implementation(libs.jackson.module.kotlin)
}
