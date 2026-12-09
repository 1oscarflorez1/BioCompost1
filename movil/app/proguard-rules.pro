# Minify está desactivado en release (ver app/build.gradle.kts).
# Si algún día se activa, estas reglas protegen los DTO que Gson llena por reflexión.
-keep class com.biocompost.app.data.remote.dto.** { *; }
-keepattributes Signature, *Annotation*
