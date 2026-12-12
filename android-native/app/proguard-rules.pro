# NOIR ProGuard / R8 Rules
-keepattributes Signature
-keepattributes *Annotation*

# Kotlin Serialization
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keepclassmembers class com.tejasjain.noir.network.** { *; }
-keepclassmembers class com.tejasjain.noir.domain.model.** { *; }

# Room
-keepclassmembers class com.tejasjain.noir.database.** { *; }

# Media3
-dontwarn androidx.media3.**
