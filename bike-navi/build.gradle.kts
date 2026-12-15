plugins {
    id("ttech.android.app")
}

android {
    namespace = "com.ttech.bikenavi"

    defaultConfig {
        applicationId = "com.ttech.bikenavi"
        versionCode = 4
        versionName = "1.0.3"
    }
}

dependencies {
    implementation(project(":track-common"))
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.okhttp)
    testImplementation(libs.okhttp.mockwebserver)
}
