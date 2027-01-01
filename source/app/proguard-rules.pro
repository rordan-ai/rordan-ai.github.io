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
