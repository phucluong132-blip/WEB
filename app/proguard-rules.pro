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

# Preserve JavascriptInterface bridge methods used by WebView
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Preserve Reader Mode & UpdateMetadata data models
-keep class com.example.update.UpdateMetadata { *; }
-keep class com.example.browser.ReaderArticle { *; }
-keep class com.example.browser.ReaderBlock { *; }

# ZXing & Biometric
-dontwarn com.google.zxing.**

# Keep FileProvider & AndroidX core startup classes
-keep class androidx.core.content.FileProvider { *; }

# Kotlin Coroutines & Lifecycle
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# Keep stack trace line numbers cleanly for crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
