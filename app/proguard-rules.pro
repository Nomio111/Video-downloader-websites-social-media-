# Keep yt-dlp, common helpers, FFmpeg wrappers, and Jackson mappers
-keep class com.yausername.** { *; }
-keep class org.apache.commons.compress.** { *; }
-keep class org.apache.commons.io.** { *; }
-dontwarn com.yausername.**
-dontwarn org.apache.commons.**

# Keep Whisper JNI bridge & data classes
-keep class dev.ffmpegkit.whisper.** { *; }

# Keep Google ML Kit (OCR & on-device Translate) classes, options, and dynamic registrars
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.vision.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-keep class com.google.android.gms.dynamite.** { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-keep interface com.google.mlkit.vision.text.TextRecognizerOptionsInterface { *; }
-keep class * implements com.google.mlkit.vision.text.TextRecognizerOptionsInterface { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.internal.mlkit_**

# Keep SMBJ, MBassador (net.engio.mbassy) reflection handlers, and BouncyCastle providers
-keep class com.hierynomus.** { *; }
-keep class net.engio.mbassy.** { *; }
-keepclassmembers class * {
    @net.engio.mbassy.listener.Handler <methods>;
}
-keep class org.bouncycastle.** { *; }
-keepattributes *Annotation*, Signature, EnclosingMethod
-dontwarn com.hierynomus.**
-dontwarn net.engio.mbassy.**
-dontwarn javax.el.**
-dontwarn org.bouncycastle.**
-dontwarn org.slf4j.**
-dontwarn javax.security.sasl.**

# Keep Navigation3 keys & Kotlin serialization
-keep,includedescriptorclasses class com.example.videodownloader.Main { *; }
-keep class com.example.videodownloader.NavigationKeys** { *; }
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.example.videodownloader.**$$serializer { *; }
-keepclassmembers class com.example.videodownloader.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.videodownloader.** {
    kotlinx.serialization.KSerializer serializer(...);
}
