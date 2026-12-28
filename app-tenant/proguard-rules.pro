# StayLynf Resident (:app-tenant) R8 / ProGuard Release Rules

# Preserve line numbers and source filenames for readable crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlinx Serialization (DTOs & custom serializers like EpochMillisSerializer)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.nuvi.staylynf.core.network.dto.**$$serializer { *; }
-keepclassmembers class com.nuvi.staylynf.core.network.dto.** {
    *** Companion;
}
-keepclasseswithmembers class com.nuvi.staylynf.core.network.dto.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.nuvi.staylynf.core.network.dto.EpochMillisSerializer { *; }

# Retrofit & OkHttp
-keepattributes Signature, Exceptions, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-keep class com.nuvi.staylynf.core.network.StayLynfApiService { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**

# Room & WorkManager
-keep class * extends androidx.room.RoomDatabase
-keep class com.nuvi.staylynf.core.sync.OutboxSyncWorker { *; }

# Keep domain models & enums used via valueOf()
-keep enum com.nuvi.staylynf.core.model.** { *; }

# Strip verbose debug logs in production release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
