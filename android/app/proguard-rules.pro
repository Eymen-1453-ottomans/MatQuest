# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.matquest.app.data.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.matquest.app.data.**$$serializer { *; }
# Room varlıkları
-keep class com.matquest.app.data.** { *; }
