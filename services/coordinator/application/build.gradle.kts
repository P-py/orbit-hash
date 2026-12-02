plugins { id("orbithash.kotlin-library") }

dependencies {
    api(project(":services:coordinator:domain"))
    implementation(libs.kotlinx.coroutines.core)
}
