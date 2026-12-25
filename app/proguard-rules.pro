# Keep Firebase RTDB data classes from being obfuscated if R8/ProGuard is enabled
-keepclassmembers class com.remotetoggle.app.data.model.** { *; }
-keepattributes Signature
-keepattributes *Annotation*
