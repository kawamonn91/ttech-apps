plugins {
    id("ttech.android.app")
}

android {
    namespace = "com.ttech.runtracker"

    defaultConfig {
        applicationId = "com.ttech.runtracker"
        versionCode = 2
        versionName = "1.0.1"
    }
}

dependencies {
    implementation(project(":track-common"))
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.okhttp)
    testImplementation(libs.okhttp.mockwebserver)
}
