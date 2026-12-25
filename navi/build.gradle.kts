plugins {
    id("ttech.android.app")
}

android {
    namespace = "com.ttech.navi"

    defaultConfig {
        applicationId = "com.ttech.navi"
        versionCode = 11
        versionName = "1.5.4"
    }
}

dependencies {
    implementation(project(":track-common"))
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.okhttp)
    // Android Auto(車の画面)にナビ画面を出すため
    implementation(libs.androidx.car.app)
    implementation(libs.androidx.car.app.projected)
    testImplementation(libs.okhttp.mockwebserver)
}
