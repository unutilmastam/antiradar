plugins {
    alias(libs.plugins.ogoh.android.library)
    alias(libs.plugins.ogoh.android.compose)
    alias(libs.plugins.roborazzi)
}

android {
    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Compose draws through RenderNode on recent SDKs: without the hardware PixelCopy mode
        // Robolectric captures only the window background and every screenshot comes out empty.
        unitTests.all { it.systemProperty("robolectric.pixelCopyRenderMode", "hardware") }
    }
}

// Screenshot tests need the debug-only ui-test-manifest; release unit tests would only repeat them.
androidComponents {
    beforeVariants(selector().withBuildType("release")) { it.enableUnitTest = false }
}

roborazzi {
    outputDir.set(file("src/test/screenshots"))
}

dependencies {
    api(project(":core:model"))

    // Robolectric runs on JUnit4; the vintage engine runs those tests on the JUnit Platform.
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.vintage.engine)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
