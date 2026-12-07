# Add project specific ProGuard rules here.
# Keep Room and Retrofit annotations are handled by their consumer rules.

# LiteRT-LM (litertlm-android) ships no consumer R8 rules, but its JNI layer
# resolves Java/Kotlin members of these classes by name. Without the keep,
# R8 renames the callback and the process aborts with
# "JNI DETECTED ERROR ... mid == null" in nativeCreateConversation.
-keep class com.google.ai.edge.litertlm.** { *; }
-keep interface com.google.ai.edge.litertlm.** { *; }

# MediaPipe Tasks calls back into Java through JNI by name as well.
-keep class com.google.mediapipe.** { *; }

# Native methods keep their names so JNI registration always finds them.
-keepclasseswithmembernames class * { native <methods>; }

# MediaPipe's optional GraphProfiler/template APIs reference classes that are
# not shipped in the AAR (auto-value, protobuf profiles). We never call them.
-dontwarn com.google.mediapipe.**
-dontwarn com.google.auto.value.**
