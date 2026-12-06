plugins {
    alias(libs.plugins.ogoh.android.library)
    alias(libs.plugins.ogoh.android.hilt)
    alias(libs.plugins.ogoh.android.compose)
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(project(":engine:alert"))
    implementation(project(":engine:brake"))
    implementation(project(":data:cameras"))
    implementation(project(":data:reports"))
    implementation(project(":core:location"))
    implementation(project(":core:datastore"))
    implementation(project(":core:audio"))
    implementation(project(":hw:laser"))

    implementation(libs.androidx.core.ktx)
    // ComposeView outside an activity: lifecycle and saved-state owners for the overlay window.
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.timber)
    implementation(libs.kotlinx.serialization.json)
}
