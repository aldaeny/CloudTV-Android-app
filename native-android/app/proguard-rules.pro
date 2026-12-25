# Keep the API DTOs and their generated serializers for kotlinx.serialization.
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-keep class co.cloudtv.app.data.** { *; }
-keepclassmembers class co.cloudtv.app.** {
    *** Companion;
}
-keepclasseswithmembers class co.cloudtv.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Retrofit interfaces are referenced only through reflection.
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**

# Media3
-dontwarn androidx.media3.**
