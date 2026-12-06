import org.gradle.api.Plugin
import org.gradle.api.Project

/** Pure Kotlin module (no Android imports): :core:model, :engine:*. */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("org.jetbrains.kotlin.jvm")
            configureKotlinJvm()
        }
    }
}
