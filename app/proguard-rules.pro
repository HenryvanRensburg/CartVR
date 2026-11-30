-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Kotlinx Serialization (R8 full mode safe across DTOs, API clients, and Supabase-kt)
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep @kotlinx.serialization.Serializable class com.cartvr.app.** { *; }
-keep,includedescriptorclasses class com.cartvr.app.**$$serializer { *; }
-keepclassmembers class com.cartvr.app.data.remote.dto.** { *** Companion; }
-keepclassmembers class com.cartvr.app.data.calendar.** { *** Companion; }
-keepclassmembers class com.cartvr.app.data.updater.** { *; }
-keepclassmembers class com.cartvr.app.data.remote.OpenFoodFactsClient* { *; }

-keep @kotlinx.serialization.Serializable class io.github.jan.supabase.** { *; }
-keep,includedescriptorclasses class io.github.jan.supabase.**$$serializer { *; }

# Google Play Services Auth / Identity
-keep @com.google.android.gms.common.annotation.KeepName class *
-keepnames class * implements android.os.Parcelable
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
-keep class com.google.android.gms.auth.** { *; }

# Ktor / OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn io.ktor.**

# WorkManager
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# CameraX & ML Kit Barcode Scanning
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# Jetpack Glance AppWidgets
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * implements androidx.glance.appwidget.action.ActionCallback { *; }
-keep class com.cartvr.app.widget.** { *; }
