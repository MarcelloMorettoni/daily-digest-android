# Keep MediaPipe / LiteRT GenAI native bindings.
-keep class com.google.mediapipe.** { *; }
-keep class com.google.ai.edge.** { *; }
-dontwarn com.google.ai.edge.**

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class com.dailydigest.edge.data.** {
    public static **$Companion Companion;
}
