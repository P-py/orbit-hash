plugins { `kotlin-dsl` }

dependencies {
    implementation(libs.gradle.plugin.kotlin)
    implementation(libs.gradle.plugin.kotlin.allopen)
    implementation(libs.gradle.plugin.spring.boot)
    implementation(libs.gradle.plugin.protobuf)
    implementation(libs.gradle.plugin.kover)
    implementation(libs.gradle.plugin.ktlint)
}
