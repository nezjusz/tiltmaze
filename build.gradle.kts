buildscript {
    repositories { google(); mavenCentral() }
    // Android's plugin has Kotlin built in; this picks the version Compose matches.
    dependencies { classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0") }
}
plugins {
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
}
