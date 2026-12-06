plugins {
    alias(libs.plugins.ogoh.android.feature)
}

dependencies {
    implementation(project(":core:datastore"))
    implementation(libs.maplibre.android)
}
