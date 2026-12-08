// Archivo de construcción raíz: solo declara los plugins; cada módulo decide cuáles aplica.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.google.services) apply false
}
