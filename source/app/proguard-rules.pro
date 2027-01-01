# The WebRTC AAR ships without consumer rules. Its native library looks up
# these callbacks, their declaring classes and their parameter types by name.
-keepclasseswithmembers,includedescriptorclasses class org.webrtc.** {
    @org.webrtc.CalledByNative *;
}
-keepclasseswithmembers,includedescriptorclasses class org.jni_zero.** {
    @org.jni_zero.CalledByNative *;
}

# ONNX JNI resolves types by their full Java names.
-keep class ai.onnxruntime.** { *; }

# Vosk resolves native method names via JNA in minified builds.
-keep class org.vosk.** { *; }
-keep class com.sun.jna.** { *; }


# JNA's desktop-only Native.AWT helper is referenced by its kept JNI classes.
# Android uses the Vosk bindings only and never calls these desktop window APIs.
-dontwarn java.awt.Component
-dontwarn java.awt.GraphicsEnvironment
-dontwarn java.awt.HeadlessException
-dontwarn java.awt.Window
