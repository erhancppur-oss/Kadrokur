-keepattributes SourceFile,LineNumberTable,*Annotation*
-keep class com.google.android.libraries.identity.googleid.** { *; }
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }

# firebase-auth: its own rules (ignored in build.gradle) limited to its own classes, which are read by reflection.
# When firebase-auth is updated, compare with the proguard.txt inside its aar.
-keep class com.google.android.gms.internal.firebase-auth-api.** { *; }
-dontwarn com.google.appengine.api.**
-dontwarn okio.**
-dontwarn org.apache.**
-dontwarn retrofit.**
-dontwarn rx.**
