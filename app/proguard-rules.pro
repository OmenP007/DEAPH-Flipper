# Keep JNI methods called from native C/C++ layer
-keepclasseswithmembernames class * {
    native <methods>;
}
-keep class com.deaph.flipper.nativecore.FlipperNativeBridge { *; }

# Keep Android HCE service entry point
-keep class com.deaph.flipper.hal.FlipperHceService { *; }

# Keep stack trace line numbers readable
-keepattributes SourceFile,LineNumberTable
