# Add project specific ProGuard rules here.
# Preserve Firestore model classes, annotations, and Kotlin metadata for R8 release builds
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }

-keep class com.example.data.model.** { *; }
-keepclassmembers enum com.example.data.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve ZXing & ML Kit Barcode runtime classes
-keep class com.google.zxing.** { *; }
-keep class com.google.mlkit.vision.barcode.** { *; }
-dontwarn com.google.mlkit.**
