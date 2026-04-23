// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    // google-services plugin is required for Firebase — reads google-services.json
    alias(libs.plugins.google.services) apply false
}
