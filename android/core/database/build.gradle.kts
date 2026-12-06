plugins {
    alias(libs.plugins.ogoh.android.library)
    alias(libs.plugins.ogoh.android.hilt)
}

dependencies {
    api(project(":core:model"))
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.kotlinx.coroutines.android)

    // Room in-memory tests run under Robolectric (JUnit4 → vintage engine).
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.vintage.engine)
    testImplementation(libs.robolectric)
}
