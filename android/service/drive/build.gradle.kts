plugins {
    alias(libs.plugins.ogoh.android.library)
    alias(libs.plugins.ogoh.android.hilt)
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":engine:alert"))
    implementation(project(":engine:brake"))
    implementation(project(":data:cameras"))
    implementation(project(":data:reports"))
    implementation(project(":core:location"))
    implementation(project(":core:datastore"))
    implementation(project(":core:audio"))
    implementation(project(":hw:laser"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.timber)
    implementation(libs.kotlinx.serialization.json)
}
