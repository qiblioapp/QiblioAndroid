# Qıblio – R8 / ProGuard rules for release builds.

# Keep line numbers for readable crash reports.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization: keep generated serializers of the network DTOs.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class com.qiblio.app.data.remote.dto.**$$serializer { *; }
-keepclassmembers class com.qiblio.app.data.remote.dto.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.qiblio.app.data.remote.dto.** { *; }

# Retrofit service interfaces (generic signatures are needed for suspend functions).
-keepattributes Signature, Exceptions
-keep,allowobfuscation,allowshrinking interface com.qiblio.app.data.remote.** { *; }
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# OkHttp optional dependencies.
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Qıblio platform API DTOs (kotlinx.serialization).
-keep,includedescriptorclasses class com.qiblio.app.data.platform.**$$serializer { *; }
-keepclassmembers class com.qiblio.app.data.platform.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,allowobfuscation,allowshrinking interface com.qiblio.app.data.platform.** { *; }
# osmdroid uses reflection-free APIs; suppress warnings for optional classes.
-dontwarn org.osmdroid.**
