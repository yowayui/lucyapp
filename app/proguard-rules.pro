-dontobfuscate

# Keep generic signatures, annotations, and inner/enclosing class metadata for Injekt & serialization
-keepattributes Signature, *Annotation*, InnerClasses, EnclosingMethod

# Injekt reads injected types from the generic superclass of FullTypeReference subclasses
-keep,allowshrinking class * extends uy.kohesive.injekt.api.FullTypeReference

# Keep Lucy's Tachiyomi/Keiyoushi extension bridge intact (loaded via DexClassLoader)
-keep class eu.kanade.tachiyomi.** { *; }
-keep class tachiyomi.** { *; }

# Keep QuickJS JNI bridge (native methods & callbacks)
-keep class app.cash.quickjs.** { *; }

# Keep JavaScript bridge callbacks invoked by WebView pages
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep runtime dependencies exposed to dynamically loaded extensions
-keep,allowoptimization class androidx.preference.** { public protected *; }
-keep,allowoptimization class kotlin.** { public protected *; }
-keep,allowoptimization class kotlin.time.** { public protected *; }
-keep,allowoptimization class kotlinx.coroutines.** { public protected *; }
-keep,allowoptimization class kotlinx.serialization.** { public protected *; }
-keep,allowoptimization class okhttp3.** { public protected *; }
-keep,allowoptimization class okio.** { public protected *; }
-keep,allowoptimization class org.jsoup.** { public protected *; }
-keep,allowoptimization class rx.** { public protected *; }
-keep,allowoptimization class uy.kohesive.injekt.** { public protected *; }
-keep,allowoptimization class com.squareup.zstd.** { public protected *; }

-keepclassmembers class * implements java.io.Serializable {
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# RxJava 1.x
-dontwarn sun.misc.**
-dontnote rx.internal.util.PlatformDependent
-keepclassmembers class rx.internal.util.unsafe.*ArrayQueue*Field* {
    long producerIndex;
    long consumerIndex;
}
-keepclassmembers class rx.internal.util.unsafe.BaseLinkedQueueProducerNodeRef {
    rx.internal.util.atomic.LinkedQueueNode producerNode;
}
-keepclassmembers class rx.internal.util.unsafe.BaseLinkedQueueConsumerNodeRef {
    rx.internal.util.atomic.LinkedQueueNode consumerNode;
}

# OkHttp
-dontwarn okhttp3.**
-keepclasseswithmembers class okhttp3.MultipartBody$Builder { *; }

# Jsoup
-dontwarn org.jsoup.**

# kotlinx.serialization
-dontnote kotlinx.serialization.**
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class eu.kanade.**$$serializer { *; }
-keepclassmembers class eu.kanade.** {
    *** Companion;
}
-keepclasseswithmembers class eu.kanade.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OEM window extensions & test annotations
-dontwarn androidx.window.extensions.**
-dontwarn androidx.window.sidecar.**
-dontwarn com.google.errorprone.annotations.**
