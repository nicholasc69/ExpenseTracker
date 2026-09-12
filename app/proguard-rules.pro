# SpentFlow ProGuard & Code Obfuscation Rules

# Room Database Rules
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Keep Entities and Data Models from being obfuscated/renamed
-keep class com.spentflow.tracker.data.local.entity.** { *; }
-keep class com.spentflow.tracker.data.model.** { *; }

# Google Generative AI & ML Kit Rules
-keep class com.google.ai.client.generativeai.** { *; }
-keep class com.google.mlkit.vision.** { *; }

# Gson / JSON Deserialization Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
