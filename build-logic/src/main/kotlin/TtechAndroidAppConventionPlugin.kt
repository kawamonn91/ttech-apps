import com.android.build.api.dsl.ApplicationExtension
import java.util.Properties
import org.gradle.api.JavaVersion
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType

class TtechAndroidAppConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")

        val releaseSigning: Properties? = file("keystore.properties")
            .takeIf { it.exists() }
            ?.let { propsFile -> Properties().apply { propsFile.inputStream().use(::load) } }

        extensions.configure<ApplicationExtension> {
            compileSdk {
                version = release(37) { minorApiLevel = 1 }
            }

            defaultConfig {
                minSdk = 26
                targetSdk = 36
            }

            signingConfigs {
                if (releaseSigning != null) {
                    create("release") {
                        storeFile = file(releaseSigning.getProperty("storeFile"))
                        storePassword = releaseSigning.getProperty("storePassword")
                        keyAlias = releaseSigning.getProperty("keyAlias")
                        keyPassword = releaseSigning.getProperty("keyPassword")
                    }
                }
            }

            buildTypes {
                debug {
                    applicationIdSuffix = ".debug"
                }
                release {
                    signingConfig = signingConfigs.findByName("release")
                    isMinifyEnabled = true
                    isShrinkResources = true
                    proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
                }
            }

            compileOptions {
                sourceCompatibility = JavaVersion.VERSION_17
                targetCompatibility = JavaVersion.VERSION_17
            }

            androidResources {
                localeFilters += listOf("ja", "en")
            }

            buildFeatures {
                compose = true
                buildConfig = true
            }

            testOptions {
                unitTests.isReturnDefaultValues = true
            }
        }

        val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")
        dependencies {
            add("implementation", project(":common"))
            add("implementation", libs.findLibrary("androidx-core-ktx").get())
            add("implementation", libs.findLibrary("androidx-lifecycle-runtime-ktx").get())
            add("implementation", libs.findLibrary("androidx-activity-compose").get())

            add("implementation", platform(libs.findLibrary("androidx-compose-bom").get()))
            add("implementation", libs.findLibrary("androidx-compose-ui").get())
            add("implementation", libs.findLibrary("androidx-compose-ui-graphics").get())
            add("implementation", libs.findLibrary("androidx-compose-ui-tooling-preview").get())
            add("implementation", libs.findLibrary("androidx-compose-material3").get())
            add("implementation", libs.findLibrary("androidx-compose-material-icons-extended").get())
            add("debugImplementation", libs.findLibrary("androidx-compose-ui-tooling").get())

            add("implementation", libs.findLibrary("kotlinx-coroutines-android").get())
            add("implementation", libs.findLibrary("kotlinx-serialization-json").get())

            add("testImplementation", libs.findLibrary("junit").get())
            add("testImplementation", libs.findLibrary("kotlinx-coroutines-test").get())
        }
    }
}
