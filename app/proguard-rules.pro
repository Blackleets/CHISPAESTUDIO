# CHISPA Production ProGuard / R8 Rules

-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,*Annotation*

# Preserve CHISPA Firestore & Serialization models
-keep @androidx.annotation.Keep class com.example.model.** { *; }
-keepclassmembers class com.example.model.** { *; }
-keep class com.example.ui.navigation.** { *; }

# Firebase Auth, Firestore, App Check, and Firebase AI Logic
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.auth.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.messaging.** { *; }
-keep class com.example.data.ChispaMessagingService { *; }
-dontwarn com.google.firebase.appcheck.**
-dontwarn com.google.errorprone.annotations.**

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.flow.**

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.**$$serializer { *; }
-keepclassmembers class com.example.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Google Play Billing Library
-keep class com.android.billingclient.api.** { *; }

# Media3 ExoPlayer & SimpleCache
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Credential Manager & Google Sign-In
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Google Mobile Ads SDK & UMP
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.ump.** { *; }
-dontwarn com.google.android.gms.ads.**
