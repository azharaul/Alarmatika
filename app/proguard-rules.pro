# Keep Room entities and database classes
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Keep kotlinx.serialization models & generated serializers for Local JSON Backup
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.alarmatika.app.domain.backup.**$$serializer { *; }
-keepclassmembers class com.alarmatika.app.domain.backup.** {
    *** Companion;
}
-keepclasseswithmembers class com.alarmatika.app.domain.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}
