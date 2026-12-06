import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    alias(libs.plugins.ogoh.jvm.library)
}

kotlin {
    compilerOptions {
        // Loaded inside detekt 1.23.8, which runs on Kotlin 2.0.
        apiVersion.set(KotlinVersion.KOTLIN_2_0)
        languageVersion.set(KotlinVersion.KOTLIN_2_0)
    }
}

dependencies {
    compileOnly(libs.detekt.api)
    testImplementation(libs.detekt.api)
    testImplementation(libs.detekt.test)
}

// Same reason as above: tests run the rule with detekt's own Kotlin compiler.
configurations.matching { it.name.startsWith("test") }.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin" && requested.name.startsWith("kotlin-compiler")) {
            useVersion(libs.versions.detektKotlin.get())
        }
    }
}
