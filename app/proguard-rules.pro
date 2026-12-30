-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.sanobld.laststats.**$$serializer { *; }
-keepclassmembers class com.sanobld.laststats.** {
    *** Companion;
}
-dontwarn org.slf4j.**
-dontwarn javax.annotation.**

# ── R8 (release) ─────────────────────────────────────────────────────────────
# WebView bridges: JavaScript calls these methods by name.
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface

# kotlinx.serialization: keep the generated serializers of every @Serializable class of the app.
-if @kotlinx.serialization.Serializable class com.sanobld.laststats.**
-keepclassmembers class <1> {
    static <1>$Companion Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers @kotlinx.serialization.Serializable class com.sanobld.laststats.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}

# Room: the generated database implementation is created by name.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class **_Impl { *; }
-dontwarn androidx.room.paging.**

# WorkManager builds workers from their class name.
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Ktor / OkHttp optional platforms.
-dontwarn io.ktor.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn java.lang.management.**

# Readable crash reports.
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

# ML Kit (QR code scanner) creates its registrars by reflection: keep their constructors.
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_** { *; }
