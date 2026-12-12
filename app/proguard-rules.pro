# R8 rules for the optimized (sideload) and release builds.
# Most libraries (Media3, Room, Firebase, OkHttp, Coil, Compose, coroutines) ship their own rules
# inside their AARs. The rules below cover what this app does by reflection itself.

# Readable Crashlytics stack traces: keep line numbers, hide the source file name.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keep public class * extends java.lang.Exception

# Firestore maps documents onto these classes by reflection (toObjects / @DocumentId /
# @ServerTimestamp). @Keep already protects them; this also keeps their getters, setters
# and the annotations Firestore reads, should someone drop @Keep.
-keepattributes Signature,*Annotation*,EnclosingMethod,InnerClasses
-keepclassmembers class com.example.data.cloud.PlaylistProfile { *; }
-keepclassmembers class com.example.data.cloud.FavoriteItem { *; }
-keepclassmembers class com.example.data.cloud.WatchProgress { *; }

# Credential Manager finds its Play Services provider by class name.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }

# Google ID token credential is created reflectively from the sign-in response bundle.
-keep class com.google.android.libraries.identity.googleid.** { *; }
