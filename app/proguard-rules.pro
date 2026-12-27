# Keep yt-dlp, common helpers, FFmpeg wrappers, and Jackson mappers
-keep class com.yausername.** { *; }
-keep class org.apache.commons.compress.** { *; }
-keep class org.apache.commons.io.** { *; }
-dontwarn com.yausername.**
-dontwarn org.apache.commons.**

# Keep Whisper JNI bridge & data classes
-keep class dev.ffmpegkit.whisper.** { *; }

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
