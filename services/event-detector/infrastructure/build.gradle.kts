plugins { id("orbithash.spring-service") }

dependencies {
    implementation(project(":services:event-detector:application"))
    implementation(project(":libs:contracts"))
    implementation(libs.spring.boot.starter.rabbitmq)
}
