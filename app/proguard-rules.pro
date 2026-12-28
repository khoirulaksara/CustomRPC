# Preserve generic signatures for Gson TypeToken and reflection
-keepattributes Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Keep data models serialized via Gson / Java Serializable
-keep class com.example.customrpc.PresenceData { *; }
-keep class com.example.customrpc.AppOverride { *; }
-keep class com.example.customrpc.ConnectionStatus { *; }
-keep enum com.example.customrpc.ConnectionState { *; }

# Keep WebView JavaScript bridge methods
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes *Annotation*

# Gson TypeToken subclasses
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
