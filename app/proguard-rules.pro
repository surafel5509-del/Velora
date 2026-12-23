# Velora ProGuard / R8 rules.
# Add rules here as needed (Supabase-kt, kotlinx-serialization, Media3, Coil).
# kotlinx-serialization: keep generated serializers for DTOs in core:network.
-keepattributes *Annotation*, InnerClasses
-dontnote org.jetbrains.kotlin.**
-keepclassmembers,allowshrinking,allowobfuscation interface org.jetbrains.kotlinx.serialization.**
