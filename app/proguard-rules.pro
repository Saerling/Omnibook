-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn okhttp3.internal.platform.**
# El trabajo de publicaciones programadas se crea por reflexión desde WorkManager.
-keep class com.saerling.omnibook.data.ScheduledPostWorker { *; }

# Puente entre las webs (Threads, Instagram, X, TikTok) y Omnibook.
-keep class com.saerling.omnibook.data.web.HarvestBridge { *; }
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }
