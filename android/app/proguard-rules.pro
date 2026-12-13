# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.authhub.app.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.authhub.app.** { kotlinx.serialization.KSerializer serializer(...); }
# Strip debug/verbose logging from release
-assumenosideeffects class android.util.Log { public static *** d(...); public static *** v(...); public static *** i(...); }
