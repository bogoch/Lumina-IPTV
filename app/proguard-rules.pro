# R8 rules for the optimized (sideload) and release builds.
# Most libraries (Media3, Room, Firebase, OkHttp, Coil, Compose, coroutines) ship their own rules
# inside their AARs. The rules below cover what this app does by reflection itself.

# Readable crash reports straight from the device: keep class and method names, file names and
# line numbers. The in-app crash dialog and Crashlytics then show where it failed without a
# mapping file (CI does not keep one). R8 still removes unused code and optimizes.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable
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

# Chromecast: the options provider is created by name from the manifest.
-keep class com.example.data.cast.CastOptionsProvider { *; }
