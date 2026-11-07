buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // Collects the licenses of all dependencies (incl. Google SDKs) into raw resources at build time.
        classpath("com.google.android.gms:oss-licenses-plugin:0.13.0")
    }
}

plugins {
    id("com.android.application") version "8.11.1" apply false
    id("org.jetbrains.kotlin.android") version "2.2.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.0" apply false
}
