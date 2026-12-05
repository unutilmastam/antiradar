import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/** Shared values from docs/01-architecture.md §2.1. */
internal object OgohConfig {
    const val COMPILE_SDK = 35
    const val TARGET_SDK = 35
    const val MIN_SDK = 23
    val JAVA_VERSION = JavaVersion.VERSION_17
    val JVM_TARGET = JvmTarget.JVM_17
}

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/** Namespace from the Gradle path: ":core:model" -> "uz.itcode.ogoh.core.model". */
internal val Project.ogohNamespace: String
    get() = "uz.itcode.ogoh" + path.replace(':', '.').replace('-', '_')

internal fun Project.configureKotlinAndroid(extension: CommonExtension<*, *, *, *, *, *>) {
    extension.apply {
        compileSdk = OgohConfig.COMPILE_SDK
        defaultConfig {
            minSdk = OgohConfig.MIN_SDK
        }
        compileOptions {
            sourceCompatibility = OgohConfig.JAVA_VERSION
            targetCompatibility = OgohConfig.JAVA_VERSION
        }
        testOptions {
            unitTests.all { it.useJUnitPlatform() }
        }
    }
    extensions.configure<KotlinAndroidProjectExtension> {
        compilerOptions {
            jvmTarget.set(OgohConfig.JVM_TARGET)
        }
    }
    addJUnit5()
}

internal fun Project.configureKotlinJvm() {
    extensions.configure<JavaPluginExtension> {
        sourceCompatibility = OgohConfig.JAVA_VERSION
        targetCompatibility = OgohConfig.JAVA_VERSION
    }
    extensions.configure<KotlinJvmProjectExtension> {
        compilerOptions {
            jvmTarget.set(OgohConfig.JVM_TARGET)
        }
    }
    tasks.withType<Test>().configureEach { useJUnitPlatform() }
    addJUnit5()
}

private fun Project.addJUnit5() {
    dependencies {
        add("testImplementation", platform(libs.findLibrary("junit-bom").get()))
        add("testImplementation", libs.findLibrary("junit-jupiter").get())
        add("testRuntimeOnly", libs.findLibrary("junit-platform-launcher").get())
    }
}
