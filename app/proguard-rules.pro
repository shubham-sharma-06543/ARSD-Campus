# Keep PdfBox Android resources and classes used via reflection
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn org.bouncycastle.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**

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

# WorkManager stores a worker's class name in its database and builds the worker from that name,
# so R8 renaming either of these would stop the background record check and the update check with
# nothing on screen and nothing in a log a student ever reads. They are kept by name, with the
# constructor WorkManager calls.
-keep class com.arsdportal.notifications.ArsdSyncWorker { <init>(...); }
-keep class com.arsdportal.notifications.UpdateCheckWorker { <init>(...); }
