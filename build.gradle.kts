// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    // Plugin Firebase. Baru diterapkan di :app jika app/google-services.json ada.
    id("com.google.gms.google-services") version "4.4.2" apply false
}