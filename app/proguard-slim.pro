# Build debug: R8 hanya dipakai untuk membuang kelas Jetpack Compose yang tidak terpakai.
# Semua kelas lain (launcher, Godot, ML Kit, CameraX, Media3, ...) dipertahankan utuh.
-dontobfuscate
-dontoptimize
-keepattributes *
-keep class !androidx.compose.**,** { *; }
-dontwarn **
-ignorewarnings
