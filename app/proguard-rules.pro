# Horizon YT Music ProGuard / R8 rules

# Preserve WebView JavaScript bridge methods
-keep class com.horizon.ytmusic.webview.HorizonJsBridge { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Preserve kotlinx.serialization @Serializable models & generated serializers
-keepattributes *Annotation*, InnerClasses, Signature
-keep,includedescriptorclasses class com.horizon.ytmusic.data.**$$serializer { *; }
-keepclassmembers class com.horizon.ytmusic.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.horizon.ytmusic.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-dontwarn kotlinx.serialization.**
