# Keep kotlinx.serialization classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.folio.notes.model.**$$serializer { *; }
-keepclassmembers class com.folio.notes.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.folio.notes.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
