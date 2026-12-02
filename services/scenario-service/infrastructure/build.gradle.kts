plugins { id("orbithash.spring-service") }

dependencies {
    implementation(project(":services:scenario-service:application"))
    implementation(project(":libs:contracts"))
    implementation(libs.spring.boot.starter.grpc.server)
}
