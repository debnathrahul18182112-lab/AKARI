# AKARI v2.7.0 R8 / ProGuard optimization rules
# Keep line numbers & source file metadata for readable crash diagnostics
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Kotlin metadata, coroutines & serialization
-keep class kotlin.Metadata { *; }
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.serialization.** { *; }
-keep,includedescriptorclasses class com.example.model.** { *; }
-keep,includedescriptorclasses class com.example.sources.** { *; }

# Room database, entities, DAOs & generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep class com.example.data.** { *; }
-dontwarn androidx.room.paging.**

# Media3 / ExoPlayer & MediaSession
-keep class androidx.media3.** { *; }
-keep interface androidx.media3.** { *; }
-keep class com.example.player.PlaybackService { *; }
-dontwarn androidx.media3.**

# OkHttp / Okio / Conscrypt optional platform dependencies
-keepattributes Signature
-keepattributes *Annotation*
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**

# Coil image loading
-keep class coil.** { *; }
-dontwarn coil.**

# WebView JS interfaces (YouTube Music account sign-in & cookie capture)
-keepclassmembers class com.example.ui.account.** {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.example.ui.account.** { *; }

# Android components
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider
