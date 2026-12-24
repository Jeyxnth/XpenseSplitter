// Top-level build file. Declaring the Compose compiler plugin at 2.5.0 also aligns
// AGP's built-in Kotlin to Kotlin Gradle plugin 2.5.0.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.google.services) apply false
}
