# Keep Kotlinx Serialization
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keepclassmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class **$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.idlix.tv.**$$serializer { *; }

# Preserve Data Models & StoredCookie for JSON serialization
-keep class com.idlix.tv.data.model.** { *; }
-keep class com.idlix.tv.data.local.AuthCookieJar$StoredCookie** { *; }

# Preserve WebView JavascriptInterface bridge (Cloudflare Turnstile)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Debug symbols & stack trace line numbers deobfuscation
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Retrofit & OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }
-keep interface com.idlix.tv.data.api.*Service { *; }
-keepattributes Exceptions

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
