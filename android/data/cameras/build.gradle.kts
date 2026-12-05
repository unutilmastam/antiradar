plugins {
    alias(libs.plugins.ogoh.android.library)
    alias(libs.plugins.ogoh.android.hilt)
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:database"))
    implementation(project(":core:network"))
    // Builds the CameraIndex after every sync (01 §2.3).
    api(project(":engine:alert"))

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.work.runtime)
    implementation(libs.timber)

    testImplementation(libs.kotlinx.coroutines.test)
}
