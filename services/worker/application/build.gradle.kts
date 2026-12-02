plugins { id("orbithash.kotlin-library") }

dependencies {
    api(project(":libs:physics"))
    api(project(":libs:shared-kernel"))
    implementation(libs.kotlinx.coroutines.core)
}
