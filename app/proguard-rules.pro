# Velo Browser ProGuard / R8 Rules for Release builds

# Preserve BuildConfig version metadata used by AppUpdater
-keep class com.example.BuildConfig { *; }

# Preserve Room Database, Entities, DAOs, and generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keepclassmembers class * {
    @androidx.room.* <fields>;
    @androidx.room.* <methods>;
}

# Preserve WebView JavascriptInterface bridge & annotations (Reader Mode / Video PiP hook)
-keepattributes *Annotation*,JavascriptInterface,SourceFile,LineNumberTable
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.example.browser.WebViewPoolManager$** { *; }
-keepclassmembers class * extends android.webkit.WebViewClient { *; }
-keepclassmembers class * extends android.webkit.WebChromeClient { *; }

# Preserve Reader Mode & UpdateMetadata data models
-keep class com.example.update.UpdateMetadata { *; }
-keep class com.example.browser.ReaderExtractor { *; }
-keep class com.example.browser.ReaderArticle { *; }
-keep class com.example.browser.ReaderBlock { *; }
-keep class com.example.browser.ReaderBlock$** { *; }

# BiometricPrompt, CameraX & ZXing
-keep class androidx.biometric.** { *; }
-dontwarn androidx.biometric.**
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# Keep FileProvider & AndroidX core startup classes
-keep class androidx.core.content.FileProvider { *; }

# Kotlin Coroutines & Lifecycle
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

-renamesourcefileattribute SourceFile
