# NetStar TV - Release R8 / ProGuard Keep Rules

# Preserve generic signatures, annotations, and stack trace line numbers
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,JavascriptInterface
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Explicit @Keep support
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Preserve JNI native method names
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# =====================================================================
# LibVLC (JNI callbacks from libvlc.so / libvlcjni.so)
# =====================================================================
-keep class org.videolan.libvlc.** { *; }
-keep interface org.videolan.libvlc.** { *; }
-keep enum org.videolan.libvlc.** { *; }
-keep class org.videolan.libvlc.util.** { *; }
-dontwarn org.videolan.libvlc.**

# =====================================================================
# Media3 / ExoPlayer (HLS, DASH, SmoothStreaming, RTSP, DRM, Extractors)
# =====================================================================
-keepclassmembers class androidx.media3.** {
    public <init>(...);
}
-keep class androidx.media3.exoplayer.hls.** { *; }
-keep class androidx.media3.exoplayer.dash.** { *; }
-keep class androidx.media3.exoplayer.smoothstreaming.** { *; }
-keep class androidx.media3.exoplayer.rtsp.** { *; }
-keep class androidx.media3.exoplayer.drm.** { *; }
-keep class androidx.media3.extractor.** { *; }
-keep class androidx.media3.decoder.** { *; }
-keep class androidx.media3.datasource.** { *; }
-keep class androidx.media3.ui.** { *; }
-dontwarn androidx.media3.**

# =====================================================================
# WebView & JavaScript Bridges (e.g., NetStarPlayerBridge in WebBridge)
# =====================================================================
-keep class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepclassmembers class * extends android.webkit.WebViewClient {
    public *;
}
-keepclassmembers class * extends android.webkit.WebChromeClient {
    public *;
}

# =====================================================================
# Stremio / AIOMetadata / M3U / JioTV / JSON Models & .ns Plugins
# =====================================================================
-keep class com.example.data.model.** { *; }
-keep class com.example.data.network.ExtensionManifestFetcher** { *; }
-keepclassmembers class com.example.data.model.** {
    <fields>;
    <methods>;
}
-keep class org.json.** { *; }
-dontwarn org.json.**

# Defensive rules if reflection / serialization annotations are used
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-dontwarn kotlinx.serialization.**
-dontwarn com.squareup.moshi.**
-dontwarn com.google.gson.**

# =====================================================================
# Room Database & Entities
# =====================================================================
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class * {
    @androidx.room.ColumnInfo <fields>;
    @androidx.room.PrimaryKey <fields>;
}
-dontwarn androidx.room.**

# =====================================================================
# OkHttp / Okio / Coil / Coroutines
# =====================================================================
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keepclassmembers class okhttp3.internal.publicsuffix.PublicSuffixDatabase {
    public static okhttp3.internal.publicsuffix.PublicSuffixDatabase get();
}
-keep class coil.** { *; }
-dontwarn coil.**
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# =====================================================================
# AndroidX / Compose / Entry Points
# =====================================================================
-keep class com.example.NetStarApp { *; }
-keep class com.example.MainActivity { *; }
