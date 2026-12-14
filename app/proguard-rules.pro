# Horizon YT Music ProGuard rules
-keepclassmembers class com.horizon.ytmusic.webview.HorizonJsBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes *Annotation*, InnerClasses
-dontwarn kotlinx.serialization.**
