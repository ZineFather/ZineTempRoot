# Rules for the minified release build.

# kotlinx.serialization keeps generated serializers for the persisted session state and log.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keep,includedescriptorclasses class com.zinefather.temproot.**$$serializer { *; }
-keepclassmembers class com.zinefather.temproot.** { *** Companion; }
-keepclasseswithmembers class com.zinefather.temproot.** { kotlinx.serialization.KSerializer serializer(...); }
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }

# Keep Shizuku binder entry points.
-keep class rikka.shizuku.** { *; }
