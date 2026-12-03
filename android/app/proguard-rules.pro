-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class sams.security.**$$serializer { *; }
-keepclassmembers class sams.security.** { *** Companion; kotlinx.serialization.KSerializer serializer(...); }
-assumenosideeffects class android.util.Log { public static *** d(...); public static *** v(...); public static *** i(...); }
# ShizukuAccess calls Shizuku.newProcess by reflection (ADR 0006).
-keepclassmembers class rikka.shizuku.Shizuku { private static *** newProcess(java.lang.String[], java.lang.String[], java.lang.String); }
