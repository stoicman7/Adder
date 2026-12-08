plugins { id("com.android.application") }
android {
    namespace = "com.stoicman7.voxtone"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.stoicman7.voxtone"
        minSdk = 26
        targetSdk = 28
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
