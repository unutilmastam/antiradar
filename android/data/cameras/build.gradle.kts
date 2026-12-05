plugins {
    alias(libs.plugins.ogoh.android.library)
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:database"))
    implementation(project(":core:network"))
}
