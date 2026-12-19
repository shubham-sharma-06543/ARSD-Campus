# Keep PdfBox Android & FontBox resources and classes used via reflection
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn com.tom_roush.fontbox.**
-dontwarn org.bouncycastle.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**

# Preserve source/line numbers and ViewModel constructors for crash traces & ViewModelProvider
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    <init>(android.app.Application);
}

# Keep Jsoup
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**

# Keep AndroidX Security Crypto & Biometric
-keep class androidx.security.crypto.** { *; }
-keep class androidx.biometric.** { *; }

# Compile-only annotations referenced by Tink inside security-crypto
-dontwarn com.google.errorprone.annotations.CanIgnoreReturnValue
-dontwarn com.google.errorprone.annotations.CheckReturnValue
-dontwarn com.google.errorprone.annotations.Immutable
-dontwarn com.google.errorprone.annotations.RestrictedApi
-dontwarn javax.annotation.Nullable
-dontwarn javax.annotation.concurrent.GuardedBy

# Explicitly preserve WorkManager workers by name for R8 release builds
-keep class com.arsdportal.notifications.ArsdSyncWorker { <init>(...); }
-keep class com.arsdportal.notifications.UpdateCheckWorker { <init>(...); }
