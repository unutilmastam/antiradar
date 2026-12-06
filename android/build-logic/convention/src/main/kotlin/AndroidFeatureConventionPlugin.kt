import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.project

/** Feature modules: Compose UI on top of :core:*. Features never depend on each other (01 §2.3). */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("ogoh.android.library")
            pluginManager.apply("ogoh.android.compose")
            dependencies {
                add("implementation", project(":core:model"))
                add("implementation", project(":core:designsystem"))
            }
        }
    }
}
