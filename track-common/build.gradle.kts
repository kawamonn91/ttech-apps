plugins {
    id("ttech.android.library")
}

android {
    namespace = "com.ttech.track"
}

dependencies {
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.okhttp)
    testImplementation(libs.okhttp.mockwebserver)
}
