-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class hardening.**$$serializer { *; }
-keepclassmembers class hardening.** { *** Companion; kotlinx.serialization.KSerializer serializer(...); }
-assumenosideeffects class android.util.Log { public static *** d(...); public static *** v(...); public static *** i(...); }
# ShizukuAccess calls Shizuku.newProcess by reflection (ADR 0006).
-keepclassmembers class rikka.shizuku.Shizuku { private static *** newProcess(java.lang.String[], java.lang.String[], java.lang.String); }
