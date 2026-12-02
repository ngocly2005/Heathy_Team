import java.util.Properties
import java.net.URI

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")

}

// Non-secret local settings. They can also be provided with Gradle -P options.
val healthLocalProperties = Properties().apply {
    val propertiesFile = rootProject.file("local.properties")
    if (propertiesFile.exists()) propertiesFile.inputStream().use { load(it) }
}
fun healthSetting(name: String, fallback: String): String =
    providers.gradleProperty(name).orNull ?: healthLocalProperties.getProperty(name, fallback)
fun quotedBuildValue(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

val releaseApiUrl = healthSetting("HEALTH_API_RELEASE_BASE_URL", "https://api.example.invalid/")
val releaseSigningNames = listOf("HEALTH_RELEASE_STORE_FILE", "HEALTH_RELEASE_STORE_PASSWORD",
    "HEALTH_RELEASE_KEY_ALIAS", "HEALTH_RELEASE_KEY_PASSWORD")
val releaseSigning = releaseSigningNames.associateWith { providers.environmentVariable(it).orNull }
val validateReleaseApiUrl = tasks.register("validateReleaseApiUrl") {
    doLast {
        val uri = runCatching { URI(releaseApiUrl) }.getOrNull()
        val host = uri?.host?.lowercase()?.trimEnd('.')
        require(uri != null && uri.scheme == "https" && !host.isNullOrBlank() &&
            !host.endsWith(".invalid") && !host.endsWith(".localhost") &&
            host !in listOf("localhost", "127.0.0.1", "[::1]", "::1") &&
            (uri.port == -1 || uri.port in 1..65535) &&
            uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null && uri.rawPath == "/") {
            "Set HEALTH_API_RELEASE_BASE_URL to the real HTTPS backend origin ending with /, without api/v1"
        }
        if (releaseSigning.values.any { it != null }) {
            require(releaseSigning.values.all { !it.isNullOrBlank() }) { "Set all four HEALTH_RELEASE signing environment variables" }
            require(file(releaseSigning.getValue("HEALTH_RELEASE_STORE_FILE")!!).isFile) { "Release keystore file is missing" }
        }
    }
}
tasks.configureEach {
    if (name == "preReleaseBuild") dependsOn(validateReleaseApiUrl)
}

android {
    namespace = "com.app_health.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.app_health.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", quotedBuildValue(
            healthSetting("GOOGLE_WEB_CLIENT_ID", "")
        ))

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        if (releaseSigning.values.all { !it.isNullOrBlank() }) {
            create("studentRelease") {
                storeFile = file(releaseSigning.getValue("HEALTH_RELEASE_STORE_FILE")!!)
                storePassword = releaseSigning["HEALTH_RELEASE_STORE_PASSWORD"]
                keyAlias = releaseSigning["HEALTH_RELEASE_KEY_ALIAS"]
                keyPassword = releaseSigning["HEALTH_RELEASE_KEY_PASSWORD"]
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "HEALTH_API_BASE_URL", quotedBuildValue(
                healthSetting("HEALTH_API_BASE_URL", "http://10.0.2.2:8000/")
            ))
        }
        release {
            buildConfigField("String", "HEALTH_API_BASE_URL", quotedBuildValue(releaseApiUrl))
            signingConfig = signingConfigs.findByName("studentRelease")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    implementation("androidx.exifinterface:exifinterface:1.4.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.google)
    implementation(libs.google.identity)
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.6.2")
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp.core)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.6.2") // Hỗ trợ khởi tạo viewModel()
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
}
