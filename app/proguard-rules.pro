# R8 / ProGuard rules for BeamDocs

# Keep ML Kit classes
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.** { *; }

# Keep Hilt generated classes
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }

# pdfbox-android (com.tom-roush) — overlay signing (S5).
# Ships consumer rules for its reflective font loading; we only silence R8 over the
# desktop/optional classes it references but that don't exist on Android.
-dontwarn java.awt.**
-dontwarn javax.**
-dontwarn org.bouncycastle.**
-dontwarn com.tom_roush.harmony.awt.**
-dontwarn com.gemalto.jp2.**
