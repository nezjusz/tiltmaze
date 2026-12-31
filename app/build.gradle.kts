plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// The release workflow sets this with -PappVersion=1.3
val appVersion = providers.gradleProperty("appVersion").getOrElse("1.11")

// 1.2 becomes 10200 and 1.2.3 becomes 10203, so newer versions always install over older ones.
val appVersionCode = appVersion.split(".").map { it.toInt() }
    .let { it[0] * 10000 + it[1] * 100 + (it.getOrNull(2) ?: 0) }

android {
    namespace = "io.github.nezjusz.tiltmaze"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "io.github.nezjusz.tiltmaze"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersion
    }
    // Releases are signed with a fixed key; other builds use the computer's own debug key.
    System.getenv("KEYSTORE_FILE")?.let { path ->
        signingConfigs.getByName("debug") { storeFile = file(path) }
    }
    buildFeatures { compose = true }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303") // Android has this built in; tests on a computer do not.
}
