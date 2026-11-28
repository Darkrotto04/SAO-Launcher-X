# Aturan ProGuard/R8 untuk SAO Launcher.
# Compose, Coil, dan DataStore sudah membawa consumer rules sendiri.

# Pertahankan nama enum (dipakai sebagai key di DataStore).
-keepclassmembers enum com.aincrad.launcher.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Pertahankan resource raw SFX dari penghapusan oleh shrinkResources.
-keep class com.aincrad.launcher.R$raw { *; }
