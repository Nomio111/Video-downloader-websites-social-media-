# Keep yt-dlp and FFmpeg wrappers
-keep class com.yausername.youtubedl_android.** { *; }
-keep class com.yausername.ffmpeg.** { *; }
-dontwarn com.yausername.**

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
