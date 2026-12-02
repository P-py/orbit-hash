plugins { id("orbithash.spring-service") }

dependencies {
    implementation(project(":services:worker:application"))
    implementation(project(":libs:contracts"))
    implementation(libs.spring.boot.starter.grpc.server)
    implementation(libs.spring.boot.starter.grpc.client)
}
