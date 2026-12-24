# ==========================================
# R8 / ProGuard Hardening (Anti-Debug / Anti-Decompile)
# ==========================================

# Strip all Log.* calls in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int i(...);
    public static int w(...);
    public static int d(...);
    public static int e(...);
    public static int println(...);
}

# Flatten package names and obfuscate aggressively
-repackageclasses 'o'
-allowaccessmodification

# Hide original source file names; keep line numbers for Play Console crash mapping
-renamesourcefileattribute 'SourceFile'
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,LineNumberTable

# ==========================================
# Android System Entry Points (Protect from R8 Renaming)
# ==========================================
-keep class com.example.MainActivity { *; }
-keep class androidx.core.content.FileProvider { *; }

# ==========================================
# OkHttp, Okio, Moshi & org.json
# ==========================================
-dontwarn okhttp3.**
-dontwarn okio.**
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keep class com.squareup.moshi.** { *; }
-dontwarn com.squareup.moshi.**
-keep class org.json.** { *; }
-dontwarn org.json.**

# ==========================================
# Room, Startup & Coroutines (Transitive R8 Full-Mode Safety)
# ==========================================
-keep class androidx.room.RoomDatabase { *; }
-keep class * extends androidx.room.RoomDatabase { <init>(); *; }
-keep class androidx.startup.** { *; }
-keep class * implements androidx.startup.Initializer { <init>(); }
-dontwarn androidx.room.**
-dontwarn kotlinx.coroutines.**

# ==========================================
# Security / JNI Guard
# ==========================================
-keep class com.example.security.NativeBridge { *; }
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}
