# Keep kotlinx.serialization rules
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class at.gabl.calendar.**$$serializer { *; }
-keepclassmembers class at.gabl.calendar.** {
    *** Companion;
}
-keepclasseswithmembers class at.gabl.calendar.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep line numbers so Play Console can turn obfuscated crash reports back into readable ones
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile
