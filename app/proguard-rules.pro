# 保留 kotlinx.serialization 生成的序列化器
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.example.passwordvault.data.backup.**$$serializer { *; }
-keepclassmembers class com.example.passwordvault.data.backup.** { *** Companion; }
-keepclasseswithmembers class com.example.passwordvault.data.backup.** { kotlinx.serialization.KSerializer serializer(...); }
