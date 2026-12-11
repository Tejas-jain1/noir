# NOIR ProGuard / R8 Rules
-keepattributes Signature
-keepattributes *Annotation*

# Kotlin Serialization
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class kotlinx.serialization.json.** { *; }

# Media3
-dontwarn androidx.media3.**
