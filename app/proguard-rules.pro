# Project-specific R8/ProGuard rules for Prof. NEET

# Preserve line numbers for readable Play Console crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Firebase & Play Integrity
-keepattributes Signature,RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class com.google.firebase.** { *; }
-dontwarn com.google.firebase.appcheck.debug.**

# ML Kit Text Recognition
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# Local data models used across state & serialization
-keep class com.example.data.** { *; }
