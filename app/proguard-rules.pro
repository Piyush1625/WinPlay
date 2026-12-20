# Keep WinPlay Core & SDK IPC / AIDL classes
-keep class com.winplay.sdk.** { *; }
-keep class com.winplay.core.runtime.NodeJsPolyfillBridge { *; }
-keep class com.winplay.core.runtime.NodeJsPolyfillBridge$** { *; }

# CRITICAL: Preserve @JavascriptInterface methods for synchronous nw.js/fs polyfill
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.winplay.**$$serializer { *; }
-keepclassmembers class com.winplay.** {
    *** Companion;
}
-keepclasseswithmembers class com.winplay.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Ktor CIO & Coroutines on Android R8
-keep class io.ktor.** { *; }
-dontwarn io.ktor.**
-dontwarn kotlinx.io.**
-dontwarn org.slf4j.**
-dontwarn java.lang.instrument.**
-dontwarn java.lang.management.**
-dontwarn javax.naming.**
-dontwarn sun.misc.**
