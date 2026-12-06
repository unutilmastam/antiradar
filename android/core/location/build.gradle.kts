plugins {
    alias(libs.plugins.ogoh.android.library)
    alias(libs.plugins.ogoh.android.hilt)
}

dependencies {
    api(project(":core:model"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.timber)
}
