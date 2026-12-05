plugins {
    alias(libs.plugins.ogoh.android.library)
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":engine:alert"))
    implementation(project(":engine:brake"))
    implementation(project(":data:cameras"))
    implementation(project(":data:reports"))
    implementation(project(":core:location"))
    implementation(project(":core:audio"))
    implementation(project(":hw:laser"))
}
