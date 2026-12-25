# Keep JNI methods called from native C/C++ layer
-keepclasseswithmembernames class * {
    native <methods>;
}
