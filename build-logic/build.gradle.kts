import org.gradle.accessors.dm.LibrariesForLibs

plugins {
    `kotlin-dsl`
}

val libs = the<LibrariesForLibs>()

dependencies {
    implementation("com.android.tools.build:gradle:${libs.versions.agp.get()}")
    implementation("org.jetbrains.kotlin:compose-compiler-gradle-plugin:${libs.versions.kotlin.get()}")
    implementation("org.jetbrains.kotlin:kotlin-serialization:${libs.versions.kotlin.get()}")
}

gradlePlugin {
    plugins {
        register("androidApp") {
            id = "ttech.android.app"
            implementationClass = "TtechAndroidAppConventionPlugin"
        }
        register("androidLibrary") {
            id = "ttech.android.library"
            implementationClass = "TtechAndroidLibraryConventionPlugin"
        }
    }
}
