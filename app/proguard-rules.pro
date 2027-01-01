# SpentFlow ProGuard & R8 Rules

# Room Database & SQLCipher Rules
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
-keep class net.zetetic.** { *; }
-dontwarn net.zetetic.**

# ML Kit On-Device Text Recognition (defensive keep for JNI / reflection)
-keep class com.google.mlkit.vision.text.** { *; }
-dontwarn com.google.mlkit.**

# Jetpack WindowManager & OEM Foldable Extensions (Samsung One UI / Galaxy Z Fold)
-keep class androidx.window.extensions.** { *; }
-dontwarn androidx.window.extensions.**
-keep class androidx.window.sidecar.** { *; }
-dontwarn androidx.window.sidecar.**

# Strip verbose/debug/info/warning logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
}
