plugins {
    id("ttech.android.app")
}

android {
    namespace = "com.ttech.driverecord"

    defaultConfig {
        applicationId = "com.ttech.driverecord"
        versionCode = 10
        versionName = "1.4.2"
    }
}

dependencies {
    implementation(project(":track-common"))
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.okhttp)
    // Android Auto の接続状態(CarConnection)を知るために使う。アプリ自体は Android Auto の画面には出さない
    implementation(libs.androidx.car.app)
    testImplementation(libs.okhttp.mockwebserver)
}
